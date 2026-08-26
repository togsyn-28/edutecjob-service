package com.togsyn.tech.service;

import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentTransactionServiceTest {

    private static final String RAZORPAY_SECRET = "test-secret";

    @Mock private WalletRepository walletRepo;
    @Mock private WalletTransactionRepository txnRepo;
    @Mock private PaymentOrderRepository paymentOrderRepository;

    private PaymentTransactionService paymentTransactionService;
    private PaymentOrderStatusService paymentOrderStatusService;
    private WalletService walletService;

    @BeforeEach
    void setUp() {
        paymentTransactionService = new PaymentTransactionService();
        ReflectionTestUtils.setField(paymentTransactionService, "walletRepo", walletRepo);
        ReflectionTestUtils.setField(paymentTransactionService, "txnRepo", txnRepo);
        ReflectionTestUtils.setField(paymentTransactionService, "paymentOrderRepository", paymentOrderRepository);
        ReflectionTestUtils.setField(paymentTransactionService, "razorpayKeySecret", RAZORPAY_SECRET);
    }

    private String hmacSha256(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private Wallet buildWallet(Long walletId, String balance) {
        Wallet wallet = new Wallet();
        wallet.setWalletId(walletId);
        wallet.setBalance(new BigDecimal(balance));
        wallet.setCurrencyCode("INR");
        return wallet;
    }

    private RazorpayVerifyRequestDto buildVerifyRequest(String orderId, String paymentId, String signature) {
        RazorpayVerifyRequestDto dto = new RazorpayVerifyRequestDto();
        dto.setRazorpayOrderId(orderId);
        dto.setRazorpayPaymentId(paymentId);
        dto.setRazorpaySignature(signature);
        return dto;
    }

    // ---------- verifyAndMarkPaymentSuccess ----------

    @Test
    void verifyAndMarkPaymentSuccess_ShouldThrow_WhenPaymentAlreadyProcessed() {
        when(txnRepo.existsByGatewayPaymentId("pay_1")).thenReturn(true);

        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");

        assertThrows(DuplicatePaymentException.class,
                () -> paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request));
        verify(paymentOrderRepository, never()).findByGatewayOrderId(any());
    }

    @Test
    void verifyAndMarkPaymentSuccess_ShouldThrow_WhenOrderNotFound() {
        when(txnRepo.existsByGatewayPaymentId("pay_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("order_1")).thenReturn(Optional.empty());

        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");

        assertThrows(PaymentOrderNotFoundException.class,
                () -> paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request));
    }

    @Test
    void verifyAndMarkPaymentSuccess_ShouldThrow_WhenOrderOwnedBySomeoneElse() {
        PaymentOrder order = PaymentOrder.builder()
                .userId(999L) // different owner
                .status("PENDING")
                .amount(new BigDecimal("100"))
                .build();

        when(txnRepo.existsByGatewayPaymentId("pay_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("order_1")).thenReturn(Optional.of(order));

        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");

        assertThrows(UnauthorizedAccessException.class,
                () -> paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request));
        verify(walletRepo, never()).findByUserDetails_IdForUpdate(any());
    }

    @Test
    void verifyAndMarkPaymentSuccess_ShouldThrow_WhenOrderAlreadySettled() {
        PaymentOrder order = PaymentOrder.builder()
                .userId(100L)
                .status("COMPLETED")
                .amount(new BigDecimal("100"))
                .build();

        when(txnRepo.existsByGatewayPaymentId("pay_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("order_1")).thenReturn(Optional.of(order));

        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");

        assertThrows(DuplicatePaymentException.class,
                () -> paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request));
    }

    @Test
    void verifyAndMarkPaymentSuccess_ShouldMarkFailedAndThrow_WhenSignatureInvalid() {
        PaymentOrder order = PaymentOrder.builder()
                .userId(100L)
                .status("PENDING")
                .amount(new BigDecimal("100"))
                .build();

        when(txnRepo.existsByGatewayPaymentId("pay_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("order_1")).thenReturn(Optional.of(order));

        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "totally-wrong-signature");

        assertThrows(PaymentVerificationException.class,
                () -> paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request));

        assertThat(order.getStatus()).isEqualTo("FAILED");
        verify(paymentOrderRepository).save(order);
        verify(walletRepo, never()).findByUserDetails_IdForUpdate(any());
    }

    @Test
    void verifyAndMarkPaymentSuccess_ShouldTransitionToPaymentSuccess_WhenSignatureValid() throws Exception {
        PaymentOrder order = PaymentOrder.builder()
                .userId(100L)
                .status("PENDING")
                .amount(new BigDecimal("100"))
                .gatewayOrderId("order_1")
                .build();

        String validSignature = hmacSha256("order_1|pay_1", RAZORPAY_SECRET);

        when(txnRepo.existsByGatewayPaymentId("pay_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("order_1")).thenReturn(Optional.of(order));

        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", validSignature);

        PaymentOrder result = paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request);

        assertThat(result.getStatus()).isEqualTo("PAYMENT_SUCCESS");
        verify(paymentOrderRepository).save(order);
    }

    // ---------- creditWalletForOrder ----------

    @Test
    void creditWalletForOrder_ShouldThrow_WhenOrderNotFound() {
        when(paymentOrderRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(PaymentOrderNotFoundException.class,
                () -> paymentTransactionService.creditWalletForOrder(1L, "pay_1"));
    }

    @Test
    void creditWalletForOrder_ShouldThrow_WhenOrderNotInPaymentSuccessState() {
        PaymentOrder order = PaymentOrder.builder()
                .id(1L).userId(100L).status("PENDING").amount(new BigDecimal("100")).build();
        when(paymentOrderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(IllegalStateException.class,
                () -> paymentTransactionService.creditWalletForOrder(1L, "pay_1"));
        verify(walletRepo, never()).findByUserDetails_IdForUpdate(any());
    }

    @Test
    void creditWalletForOrder_ShouldThrow_WhenWalletNotFound() {
        PaymentOrder order = PaymentOrder.builder()
                .id(1L).userId(100L).status("PAYMENT_SUCCESS").amount(new BigDecimal("100")).build();
        when(paymentOrderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(walletRepo.findByUserDetails_IdForUpdate(100L)).thenReturn(Optional.empty());

        assertThrows(WalletNotFoundException.class,
                () -> paymentTransactionService.creditWalletForOrder(1L, "pay_1"));
    }

    @Test
    void creditWalletForOrder_ShouldCreditWalletAndCompleteOrder_WhenValid() {
        PaymentOrder order = PaymentOrder.builder()
                .id(1L).userId(100L).status("PAYMENT_SUCCESS")
                .amount(new BigDecimal("100")).gatewayOrderId("order_1").build();
        Wallet wallet = buildWallet(1L, "50");

        when(paymentOrderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(walletRepo.findByUserDetails_IdForUpdate(100L)).thenReturn(Optional.of(wallet));

        Wallet result = paymentTransactionService.creditWalletForOrder(1L, "pay_1");

        assertThat(result.getBalance()).isEqualByComparingTo("150");
        assertThat(order.getStatus()).isEqualTo("COMPLETED");
        verify(walletRepo).save(wallet);
        verify(paymentOrderRepository).save(order);

        ArgumentCaptor<WalletTransaction> txnCaptor = ArgumentCaptor.forClass(WalletTransaction.class);
        verify(txnRepo).save(txnCaptor.capture());
        assertThat(txnCaptor.getValue().getTxnType()).isEqualTo("RECHARGE");
        assertThat(txnCaptor.getValue().getStatus()).isEqualTo("SUCCESS");
    }

}