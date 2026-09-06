package com.togsyn.tech.service;

import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.dto.WalletBalanceDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WalletService {

    private static final Logger logger = LoggerFactory.getLogger(WalletService.class);
    private final WalletRepository walletRepo;
    private final WalletTransactionRepository txnRepo;
    private final UserDetailsRepository userDetailsRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final CurrencyRepository currencyRepository;
    private final PaymentOrderStatusService paymentOrderStatusService;
    private final PaymentTransactionService paymentTransactionService;
    private final ViewPricingCalculator viewPricingCalculator;
    @Value("${payment.razorpay.key-secret}")
    private String razorpayKeySecret;
    @Value("${payment.service.base-url}")
    private String paymentServiceBaseUrl;
    private RestTemplate restTemplate;

    private RestTemplate httpClient() {
        if (restTemplate == null) {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(3000);
            factory.setReadTimeout(5000);
            restTemplate = new RestTemplate(factory);
        }
        return restTemplate;
    }

    @Transactional
    public Wallet createWallet(Long userId) {
        UserDetails user = userDetailsRepository.findById(userId).orElseThrow(() -> new WalletNotFoundException("User not found"));
        Wallet wallet = new Wallet();
        wallet.setUserDetails(user);
        wallet.setBalance(BigDecimal.ZERO);
        Wallet saved = walletRepo.save(wallet);
        logger.info("Wallet created. userId:{} walletId:{}", userId, saved.getWalletId());
        return saved;
    }

    private Wallet getOrCreateWallet(Long userId) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);
        if (wallet == null) {
            logger.info("Wallet auto-created for userId:{}", userId);
            return createWallet(userId);
        }
        return wallet;
    }

    @Transactional
    public void recordPendingOrder(Long userId, String gatewayOrderId, BigDecimal amount, String currency, String gateway) {
        Wallet wallet = getOrCreateWallet(userId);
        PaymentOrder order = PaymentOrder.builder().userId(userId).walletId(wallet.getWalletId()).gatewayOrderId(gatewayOrderId).amount(amount).currency(currency).gateway(gateway).status(Constants.ORDER_STATUS_PENDING).build();
        paymentOrderRepository.save(order);
        logger.info("Payment order recorded. userId:{} gatewayOrderId:{} amount:{} gateway:{}", userId, gatewayOrderId, amount, gateway);
    }

    public Wallet verifyAndCreditRazorpay(Long userId, RazorpayVerifyRequestDto request) {
        logger.info("Razorpay verification requested. userId:{} orderId:{} paymentId:{}", userId, request.getRazorpayOrderId(), request.getRazorpayPaymentId());
        PaymentOrder order = paymentTransactionService.verifyAndMarkPaymentSuccess(userId, request);
        try {
            return paymentTransactionService.creditWalletForOrder(order.getId(), request.getRazorpayPaymentId());
        } catch (Exception creditEx) {
            logger.error("Wallet credit failed after payment success. orderId:{}", order.getId(), creditEx);
            handleCreditFailureAndRefund(order.getId(), request.getRazorpayPaymentId(), order.getAmount(), creditEx.getMessage());
            throw new PaymentVerificationException("Payment was received but wallet crediting failed; a refund has been initiated.");
        }
    }

    private void handleCreditFailureAndRefund(Long orderId, String gatewayPaymentId, BigDecimal amount, String failureReason) {
        boolean marked = paymentOrderStatusService.markCreditFailed(orderId, failureReason);
        if (!marked) {
            logger.warn("Skipping refund: order was not in PAYMENT_SUCCESS when marking failed. orderId:{}", orderId);
            return;
        }
        boolean movedToPending = paymentOrderStatusService.markRefundPending(orderId);
        if (!movedToPending) {
            logger.warn("Skipping refund: order already moved out of CREDIT_FAILED (concurrent handling). orderId:{}", orderId);
            return;
        }
        initiateRefund(orderId, gatewayPaymentId, amount);
    }

    @Transactional
    public void creditFromStripeWebhook(String stripeSessionId, String stripePaymentIntentId) {
        logger.info("Stripe webhook credit requested. sessionId:{}", stripeSessionId);
        if (txnRepo.existsByGatewayPaymentId(stripePaymentIntentId)) {
            logger.warn("Duplicate Stripe payment credit blocked. paymentIntentId:{}", stripePaymentIntentId);
            throw new DuplicatePaymentException("This payment has already been processed");
        }
        PaymentOrder order = paymentOrderRepository.findByGatewayOrderId(stripeSessionId).orElseThrow(() -> new PaymentOrderNotFoundException("Unknown Stripe session"));
        if (!Constants.ORDER_STATUS_PENDING.equals(order.getStatus())) {
            logger.warn("Stripe payment order already finalized. sessionId:{} status:{}", stripeSessionId, order.getStatus());
            throw new DuplicatePaymentException("This payment order has already been settled");
        }
        Wallet wallet = walletRepo.findByUserDetails_IdForUpdate(order.getUserId()).orElseThrow(() -> new WalletNotFoundException("Wallet not found for user"));
        wallet.setBalance(wallet.getBalance().add(order.getAmount()));
        walletRepo.save(wallet);
        order.setStatus(Constants.ORDER_STATUS_COMPLETED);
        paymentOrderRepository.save(order);
        WalletTransaction txn = WalletTransaction.builder().walletId(wallet.getWalletId()).amount(order.getAmount()).txnType(TransactionType.RECHARGE.name()).status(Constants.TXN_STATUS_SUCCESS).gatewayOrderId(stripeSessionId).gatewayPaymentId(stripePaymentIntentId).build();
        txnRepo.save(txn);
        logger.info("Wallet credited via Stripe webhook. userId:{} amount:{} newBalance:{}", order.getUserId(), order.getAmount(), wallet.getBalance());
    }

    @Transactional
    public Wallet payFromWallet(Long userId, BigDecimal amount) {
        Wallet wallet = walletRepo.findByUserDetails_IdForUpdate(userId).orElseThrow(() -> {
            logger.warn("Wallet not found for userId:{}", userId);
            return new WalletNotFoundException("Wallet not found");
        });
        if (wallet.getBalance().compareTo(amount) < 0) {
            logger.warn("Insufficient balance. userId:{} balance:{} requested:{}", userId, wallet.getBalance(), amount);
            throw new InsufficientBalanceException("Insufficient balance");
        }
        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepo.save(wallet);
        createTransaction(wallet.getWalletId(), amount, TransactionType.DEBIT.name(), Constants.TXN_STATUS_SUCCESS);
        logger.info("Wallet payment successful. userId:{} amount:{} remainingBalance:{}", userId, amount, wallet.getBalance());
        return wallet;
    }

    public BigDecimal getBalance(Long userId) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);
        return wallet == null ? BigDecimal.ZERO : wallet.getBalance();
    }

    public List<WalletTransaction> getTransactions(Long userId) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);
        if (wallet == null) return List.of();
        return txnRepo.findByWalletId(wallet.getWalletId());
    }

    public Map<String, Object> getRechargeMinimum(Long userId) {
        Wallet wallet = getOrCreateWallet(userId);
        String currency = wallet.getCurrencyCode();
        BigDecimal minimum = viewPricingCalculator.getMinimumRechargeAmount(currency);
        // domesticEquivalent* lets the frontend show "(~ Rs.10)" alongside the
        // minimum for non-INR currencies, since a bare number in a weak
        // currency (e.g. 15,000 VND) is meaningless without that context.
        return Map.of(
                "currencyCode", currency,
                "minimumAmount", minimum,
                "domesticEquivalentAmount", viewPricingCalculator.getDomesticEquivalentAmount(),
                "domesticCurrencyCode", viewPricingCalculator.getDomesticCurrencyCode()
        );
    }

    @Transactional
    public Map<String, Object> initiateRecharge(Long userId, Integer amount, String method, String accessToken) {
        logger.info("Initiating recharge. userId:{} amount:{} method:{}", userId, amount, method);
        if (amount == null || amount <= 0) {
            logger.warn("Rejected recharge for non-positive amount. userId:{} amount:{}", userId, amount);
            throw new InvalidRequestException("Amount must be greater than 0");
        }
        Wallet wallet = getOrCreateWallet(userId);
        String currency = wallet.getCurrencyCode();
        BigDecimal minimum = viewPricingCalculator.getMinimumRechargeAmount(currency);
        if (BigDecimal.valueOf(amount).compareTo(minimum) < 0) {
            logger.warn("Rejected recharge below currency minimum. userId:{} amount:{} currency:{} minimum:{}", userId, amount, currency, minimum);
            throw new InvalidRequestException("Minimum recharge amount is " + minimum.stripTrailingZeros().toPlainString() + " " + currency);
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("amount", amount);
        payload.put("currency", currency);
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        String token = accessToken.startsWith("Bearer ") ? accessToken.substring(7) : accessToken;
        headers.setBearerAuth(token);
        org.springframework.http.HttpEntity<Map<String, Object>> entity = new org.springframework.http.HttpEntity<>(payload, headers);
        String url = paymentServiceBaseUrl + "/razorpay/create-order";
        logger.info("Calling payment service. url:{}", url);
        Map<String, Object> response;
        try {
            response = httpClient().postForObject(url, entity, Map.class);
        } catch (org.springframework.web.client.HttpStatusCodeException ex) {
            // Without this, a rejected currency (or any other payment-gateway
            // failure) fell through to the generic catch-all exception
            // handler as an opaque "Something went wrong" — the actual
            // reason (e.g. Razorpay not supporting this currency for the
            // account) never reached the user or even showed up cleanly in
            // these logs.
            String reason = extractGatewayErrorMessage(ex.getResponseBodyAsString());
            logger.error("Payment gateway rejected recharge. userId:{} currency:{} amount:{} reason:{}", userId, currency, amount, reason, ex);
            throw new InvalidRequestException(reason != null ? reason : "Unable to initiate payment at this time");
        }
        String gatewayOrderId = response != null ? String.valueOf(response.get("id")) : null;
        if (gatewayOrderId == null) {
            logger.error("Payment gateway did not return an order id. method:{}", method);
            throw new PaymentVerificationException("Unable to initiate payment at this time");
        }
        recordPendingOrder(userId, gatewayOrderId, BigDecimal.valueOf(amount), currency, method.toUpperCase());
        return response;
    }

    private String extractGatewayErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return null;
        }
        try {
            Map<?, ?> parsed = new com.fasterxml.jackson.databind.ObjectMapper().readValue(responseBody, Map.class);
            Object message = parsed.get("message");
            return message != null ? message.toString() : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private String generateHmacSha256(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            logger.error("Failed to compute HMAC signature", e);
            throw new PaymentVerificationException("Unable to verify payment signature");
        }
    }

    private void createTransaction(Long walletId, BigDecimal amount, String txnType, String status, String gatewayOrderId, String gatewayPaymentId) {
        Wallet wallet = walletRepo.findById(walletId).orElseThrow(() -> new WalletNotFoundException("Wallet not found"));
        WalletTransaction txn = WalletTransaction.builder().walletId(walletId).amount(amount).currencyCode(wallet.getCurrencyCode()).txnType(txnType).status(status).gatewayOrderId(gatewayOrderId).gatewayPaymentId(gatewayPaymentId).build();
        txnRepo.save(txn);
    }

    public void createTransaction(Long walletId, BigDecimal amount, String txnType, String status) {
        Wallet wallet = walletRepo.findById(walletId).orElseThrow(() -> new WalletNotFoundException("Wallet not found"));
        WalletTransaction txn = WalletTransaction.builder().walletId(walletId).amount(amount).currencyCode(wallet.getCurrencyCode()).txnType(txnType).status(status).build();
        txnRepo.save(txn);
    }

    public WalletBalanceDTO getWalletBalance(Long userId) {
        Wallet wallet = walletRepo.findByUserDetails_Id(userId);
        if (wallet == null) {
            throw new WalletNotFoundException("Wallet not found");
        }
        return new WalletBalanceDTO(wallet.getBalance(), wallet.getCurrencyCode(), resolveCurrencySymbol(wallet.getCurrencyCode()));
    }

    /**
     * Falls back to the raw currency code instead of throwing when the currency
     * reference table is missing a row for it — a data-seeding gap shouldn't 500
     * a balance-check request.
     */
    private String resolveCurrencySymbol(String currencyCode) {
        return currencyRepository.findById(currencyCode)
                .map(Currency::getSymbol)
                .orElseGet(() -> {
                    logger.warn("No currency reference row found for code:{} — falling back to raw code", currencyCode);
                    return currencyCode;
                });
    }

    private void initiateRefund(Long orderId, String paymentId, BigDecimal amount) {
        logger.info("initiateRefund called. orderId:{} paymentId:{} amount:{}", orderId, paymentId, amount);
        try {
            String url = paymentServiceBaseUrl + "/razorpay/refund";
            Map<String, Object> payload = new HashMap<>();
            payload.put("paymentId", paymentId);
            payload.put("amount", amount); // send BigDecimal rupees; gateway service converts to paise - see fix below
            Map<?, ?> response = httpClient().postForObject(url, payload, Map.class);
            String refundId = response != null ? String.valueOf(response.get("refundId")) : null;
            boolean ok = paymentOrderStatusService.markRefunded(orderId, refundId);
            logger.info("Refund initiated successfully. orderId:{} paymentId:{} refundId:{} recorded:{}", orderId, paymentId, refundId, ok);
        } catch (Exception refundEx) {
            logger.error("Refund initiation failed. orderId:{} paymentId:{}", orderId, paymentId, refundEx);
            paymentOrderStatusService.markRefundFailed(orderId, refundEx.getMessage());
        }
    }
}