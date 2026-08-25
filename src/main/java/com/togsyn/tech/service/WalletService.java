package com.togsyn.tech.service;

import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.dto.WalletBalanceDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
public class WalletService {

    private static final Logger logger = LoggerFactory.getLogger(WalletService.class);

    @Autowired private WalletRepository walletRepo;
    @Autowired private WalletTransactionRepository txnRepo;
    @Autowired private UserDetailsRepository userDetailsRepository;
    @Autowired private PaymentOrderRepository paymentOrderRepository;
    @Autowired private CurrencyRepository currencyRepository;
    @Autowired private PaymentOrderStatusService paymentOrderStatusService;


    @Value("${payment.razorpay.key-secret}")
    private String razorpayKeySecret;

    @Value("${payment.service.base-url}")
    private String paymentServiceBaseUrl;

    @Transactional
    public Wallet createWallet(Long userId) {
        UserDetails user = userDetailsRepository.findById(userId)
                .orElseThrow(() -> new WalletNotFoundException("User not found"));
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

    /**
     * Called immediately after the gateway order is created, so the amount is
     * fixed server-side BEFORE the user ever sees a payment screen. This is the
     * single source of truth used at credit time — the client can never override it.
     */
    @Transactional
    public void recordPendingOrder(Long userId, String gatewayOrderId, BigDecimal amount,
                                   String currency, String gateway) {
        Wallet wallet = getOrCreateWallet(userId);
        PaymentOrder order = PaymentOrder.builder()
                .userId(userId)
                .walletId(wallet.getWalletId())
                .gatewayOrderId(gatewayOrderId)
                .amount(amount)
                .currency(currency)
                .gateway(gateway)
                .status(Constants.ORDER_STATUS_PENDING)
                .build();
        paymentOrderRepository.save(order);
        logger.info("Payment order recorded. userId:{} gatewayOrderId:{} amount:{} gateway:{}",
                userId, gatewayOrderId, amount, gateway);
    }

    @Transactional
    public Wallet verifyAndCreditRazorpay(Long userId, RazorpayVerifyRequestDto request) {
        logger.info("Razorpay verification requested. userId:{} orderId:{} paymentId:{}",
                userId, request.getRazorpayOrderId(), request.getRazorpayPaymentId());

        if (txnRepo.existsByGatewayPaymentId(request.getRazorpayPaymentId())) {
            logger.warn("Duplicate payment credit attempt blocked. userId:{} paymentId:{}",
                    userId, request.getRazorpayPaymentId());
            throw new DuplicatePaymentException("This payment has already been processed");
        }

        PaymentOrder order = paymentOrderRepository.findByGatewayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> {
                    logger.warn("Payment order not found. orderId:{}", request.getRazorpayOrderId());
                    return new PaymentOrderNotFoundException("Unknown payment order");
                });

        if (!order.getUserId().equals(userId)) {
            logger.warn("Ownership mismatch on payment order. callerUserId:{} orderOwnerId:{} orderId:{}",
                    userId, order.getUserId(), request.getRazorpayOrderId());
            throw new UnauthorizedAccessException("You do not have access to this payment order");
        }

        if (!Constants.ORDER_STATUS_PENDING.equals(order.getStatus())) {
            logger.warn("Payment order already finalized. orderId:{} status:{}" ,
                    request.getRazorpayOrderId(), order.getStatus());
            throw new DuplicatePaymentException("This payment order has already been settled");
        }

        String payload = request.getRazorpayOrderId() + "|" + request.getRazorpayPaymentId();
        String expectedSignature = generateHmacSha256(payload, razorpayKeySecret);

        if (!expectedSignature.equals(request.getRazorpaySignature())) {
            logger.error("Razorpay signature verification FAILED. orderId:{} paymentId:{}",
                    request.getRazorpayOrderId(), request.getRazorpayPaymentId());
            order.setStatus(Constants.ORDER_STATUS_FAILED);
            paymentOrderRepository.save(order);
            throw new PaymentVerificationException("Payment signature verification failed");
        }

        // Row-locked read prevents concurrent credit races on the same wallet
        Wallet wallet = walletRepo.findByUserDetails_IdForUpdate(userId)
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for user"));

        order.setStatus(Constants.ORDER_STATUS_PAYMENT_SUCCESS
        );
        paymentOrderRepository.save(order);

        try {
            if (true){
                throw new RuntimeException("Testing refund flow");
            }

            wallet.setBalance(
                    wallet.getBalance().add(order.getAmount())
            );

            walletRepo.save(wallet);

            createTransaction(
                    wallet.getWalletId(),
                    order.getAmount(),
                    "RECHARGE",
                    "SUCCESS",
                    order.getGatewayOrderId(),
                    request.getRazorpayPaymentId()
            );

            order.setStatus(
                    Constants.ORDER_STATUS_COMPLETED
            );

            paymentOrderRepository.save(order);

        } catch (Exception ex) {

            logger.error(
                    "Wallet credit failed. orderId:{}",
                    order.getGatewayOrderId(),
                    ex
            );

            paymentOrderStatusService.markCreditFailed(
                    order.getId(),
                    ex.getMessage()
            );
            logger.info(
                    "About to call initiateRefund. orderId:{}",
                    order.getId()

            );
            initiateRefund(order.getId(),
                    request.getRazorpayPaymentId(),order.getAmount());
            logger.info(
                    "Returned from initiateRefund. orderId:{}",

                    order.getId());

            throw ex;
        }



        logger.info("Wallet credited after verified payment. userId:{} amount:{} newBalance:{}",
                userId, order.getAmount(), wallet.getBalance());

        return wallet;
    }

    /**
     * Called by the Stripe webhook after Stripe confirms checkout.session.completed.
     * Same trusted-amount pattern as Razorpay — the amount comes from the PaymentOrder
     * row created at session-creation time, never from the webhook payload's client-influenced fields.
     */
    @Transactional
    public void creditFromStripeWebhook(String stripeSessionId, String stripePaymentIntentId) {
        logger.info("Stripe webhook credit requested. sessionId:{}", stripeSessionId);

        if (txnRepo.existsByGatewayPaymentId(stripePaymentIntentId)) {
            logger.warn("Duplicate Stripe payment credit blocked. paymentIntentId:{}", stripePaymentIntentId);
            throw new DuplicatePaymentException("This payment has already been processed");
        }

        PaymentOrder order = paymentOrderRepository.findByGatewayOrderId(stripeSessionId)
                .orElseThrow(() -> new PaymentOrderNotFoundException("Unknown Stripe session"));

        if (!"PENDING".equals(order.getStatus())) {
            logger.warn("Stripe payment order already finalized. sessionId:{} status:{}",
                    stripeSessionId, order.getStatus());
            throw new DuplicatePaymentException("This payment order has already been settled");
        }

        Wallet wallet = walletRepo.findByUserDetails_IdForUpdate(order.getUserId())
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for user"));

        wallet.setBalance(wallet.getBalance().add(order.getAmount()));
        walletRepo.save(wallet);

        order.setStatus("COMPLETED");
        paymentOrderRepository.save(order);

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(wallet.getWalletId())
                .amount(order.getAmount())
                .txnType("RECHARGE")
                .status("SUCCESS")
                .gatewayOrderId(stripeSessionId)
                .gatewayPaymentId(stripePaymentIntentId)
                .build();
        txnRepo.save(txn);

        logger.info("Wallet credited via Stripe webhook. userId:{} amount:{} newBalance:{}",
                order.getUserId(), order.getAmount(), wallet.getBalance());
    }

    @Transactional
    public Wallet payFromWallet(Long userId, BigDecimal amount) {
        Wallet wallet = walletRepo.findByUserDetails_IdForUpdate(userId)
                .orElseThrow(() -> {
                    logger.warn("Wallet not found for userId:{}", userId);
                    return new WalletNotFoundException("Wallet not found");
                });

        if (wallet.getBalance().compareTo(amount) < 0) {
            logger.warn("Insufficient balance. userId:{} balance:{} requested:{}",
                    userId, wallet.getBalance(), amount);
            throw new InsufficientBalanceException("Insufficient balance");
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepo.save(wallet);

        createTransaction(
                wallet.getWalletId(),
                amount,
                "DEBIT",
                "SUCCESS");


        logger.info("Wallet payment successful. userId:{} amount:{} remainingBalance:{}",
                userId, amount, wallet.getBalance());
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

    /**
     * Creates the gateway order, THEN records the trusted amount server-side
     * before returning anything to the client.
     */
    @Transactional
    public Map<String, Object> initiateRecharge(Long userId, Integer amount, String method, String accessToken) {
        logger.info("Initiating recharge. userId:{} amount:{} method:{}", userId, amount, method);

        if (amount == null || amount <= 0) {
            logger.warn("Rejected recharge for non-positive amount. userId:{} amount:{}", userId, amount);
            throw new InvalidRequestException("Amount must be greater than 0");
        }

        String url;
        Map<String, Object> payload = new HashMap<>();
        payload.put("amount", amount);
        Wallet wallet = getOrCreateWallet(userId);
        String currency = wallet.getCurrencyCode();
        payload.put("currency", currency);

        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        String token = accessToken.startsWith("Bearer ") ? accessToken.substring(7) : accessToken;
        headers.setBearerAuth(token);
        org.springframework.http.HttpEntity<Map<String, Object>> entity =
                new org.springframework.http.HttpEntity<>(payload, headers);

        url = paymentServiceBaseUrl + "/razorpay/create-order";

        RestTemplate restTemplate = new RestTemplate();
        logger.info("Calling payment service. url:{}", url);
        Map<String, Object> response = restTemplate.postForObject(url, entity, Map.class);

        String gatewayOrderId = response != null ? String.valueOf(response.get("id")) : null;
        if (gatewayOrderId == null) {
            logger.error("Payment gateway did not return an order id. method:{}", method);
            throw new PaymentVerificationException("Unable to initiate payment at this time");
        }

        recordPendingOrder(userId, gatewayOrderId, BigDecimal.valueOf(amount), currency,
                method.toUpperCase());

        return response;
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
    private void createTransaction(
            Long walletId,
            BigDecimal amount,
            String txnType,
            String status,
            String gatewayOrderId,
            String gatewayPaymentId) {

        Wallet wallet = walletRepo.findById(walletId)
                .orElseThrow(() ->
                        new WalletNotFoundException("Wallet not found"));

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(walletId)
                .amount(amount)
                .currencyCode(wallet.getCurrencyCode())
                .txnType(txnType)
                .status(status)
                .gatewayOrderId(gatewayOrderId)
                .gatewayPaymentId(gatewayPaymentId)
                .build();

        txnRepo.save(txn);
    }

    public void createTransaction(
            Long walletId,
            BigDecimal amount,
            String txnType,
            String status) {

        Wallet wallet = walletRepo.findById(walletId)
                .orElseThrow(() ->
                        new WalletNotFoundException("Wallet not found"));

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(walletId)
                .amount(amount)
                .currencyCode(wallet.getCurrencyCode())
                .txnType(txnType)
                .status(status)
                .build();

        txnRepo.save(txn);
    }
    public WalletBalanceDTO getWalletBalance(Long userId) {

        Wallet wallet = walletRepo.findByUserDetails_Id(userId);

        if (wallet == null) {
            throw new WalletNotFoundException("Wallet not found");
        }

        Currency currency =
                currencyRepository
                        .findById(wallet.getCurrencyCode())
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Currency not found: "
                                                + wallet.getCurrencyCode()
                                )
                        );

        return new WalletBalanceDTO(
                wallet.getBalance(),
                wallet.getCurrencyCode(),
                currency.getSymbol()
        );
    }
    private void initiateRefund(
            Long orderId,
            String paymentId,
            BigDecimal amount) {
        logger.info("initiateRefund called. orderTd:{} paymentId:{}",orderId, paymentId, amount);

        try {
            logger.info(

                    "Marking refund as REFUND_PENDING. orderId:{}",

                    orderId
            );


            paymentOrderStatusService.markRefundPending(orderId);

            String url = paymentServiceBaseUrl + "/razorpay/refund";

            Map<String, Object> payload = new HashMap<>();
            payload.put("paymentId", paymentId);
            payload.put("amount", amount.intValue());

            RestTemplate restTemplate = new RestTemplate();

            Map<?, ?> response =
                    restTemplate.postForObject(
                            url,
                            payload,
                            Map.class
                    );
            logger.info("Refund API response recieved. response:{}");

            String refundId =
                    response != null
                            ? String.valueOf(response.get("refundId"))
                            : null;
            logger.info("Marking refund as REFUNDED. orderId:{} refundId:{}", orderId,refundId );

            paymentOrderStatusService.markRefunded(
                    orderId,
                    refundId
            );

            logger.info(
                    "Refund initiated successfully. paymentId:{} refundId:{}",
                    paymentId,
                    refundId
            );

        } catch (Exception refundEx) {
            logger.error("Exception occurred inside initiateRefund. paymentId:{}", paymentId, refundEx);

            paymentOrderStatusService.markRefundFailed(
                    orderId,
                    refundEx.getMessage()
            );

            logger.error(
                    "Refund initiation failed. paymentId:{}",
                    paymentId,
                    refundEx
            );
        }
    }

}