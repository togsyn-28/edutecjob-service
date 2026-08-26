package com.togsyn.tech.service;

import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.entity.PaymentOrder;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Holds the two short, independently-committing transactional phases of the
 * Razorpay credit flow. Deliberately separate from WalletService: calls made
 * from WalletService into this bean go through THIS bean's Spring proxy, so
 * @Transactional is honoured. (A method calling another @Transactional method
 * on `this` bypasses the proxy entirely and silently runs with no transaction
 * - that's what caused the "No active transaction" error.)
 */
@Service
public class PaymentTransactionService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentTransactionService.class);

    @Autowired private WalletRepository walletRepo;
    @Autowired private WalletTransactionRepository txnRepo;
    @Autowired private PaymentOrderRepository paymentOrderRepository;

    @Value("${payment.razorpay.key-secret}")
    private String razorpayKeySecret;

    @Transactional
    public PaymentOrder verifyAndMarkPaymentSuccess(Long userId, RazorpayVerifyRequestDto request) {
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
            logger.warn("Payment order already finalized. orderId:{} status:{}",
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

        order.setStatus(Constants.ORDER_STATUS_PAYMENT_SUCCESS);
        paymentOrderRepository.save(order);
        return order;
    }

    @Transactional
    public Wallet creditWalletForOrder(Long orderId, String gatewayPaymentId) {
        PaymentOrder order = paymentOrderRepository.findById(orderId)
                .orElseThrow(() -> new PaymentOrderNotFoundException("Unknown payment order"));

        if (!Constants.ORDER_STATUS_PAYMENT_SUCCESS.equals(order.getStatus())) {
            logger.warn("creditWalletForOrder called with unexpected status. orderId:{} status:{}",
                    orderId, order.getStatus());
            throw new IllegalStateException("Order not in PAYMENT_SUCCESS state: " + order.getStatus());
        }

        Wallet wallet = walletRepo.findByUserDetails_IdForUpdate(order.getUserId())
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for user"));

        wallet.setBalance(wallet.getBalance().add(order.getAmount()));
        walletRepo.save(wallet);

//        //TEMP TEST HOOK
//        boolean testRefund = true;
//
//        if (testRefund) {
//            throw new RuntimeException("Testing refund flow");
//        }

        WalletTransaction txn = WalletTransaction.builder()
                .walletId(wallet.getWalletId())
                .amount(order.getAmount())
                .currencyCode(wallet.getCurrencyCode())
                .txnType("RECHARGE")
                .status("SUCCESS")
                .gatewayOrderId(order.getGatewayOrderId())
                .gatewayPaymentId(gatewayPaymentId)
                .build();
        txnRepo.save(txn);

        order.setStatus(Constants.ORDER_STATUS_COMPLETED);
        paymentOrderRepository.save(order);

        logger.info("Wallet credited after verified payment. userId:{} amount:{} newBalance:{}",
                order.getUserId(), order.getAmount(), wallet.getBalance());
        return wallet;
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
}