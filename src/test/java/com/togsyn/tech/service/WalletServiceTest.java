package com.togsyn.tech.service;

import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.dto.WalletBalanceDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.*;
import com.togsyn.tech.repo.*;
import com.togsyn.tech.utility.Constants;
import com.togsyn.tech.utility.ProfileViewPricingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    private static final String RAZORPAY_SECRET = "test-secret";
    @Mock
    private WalletRepository walletRepo;
    @Mock
    private WalletTransactionRepository txnRepo;
    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private PaymentOrderRepository paymentOrderRepository;
    @Mock
    private CurrencyRepository currencyRepository;
    @Mock
    private PaymentOrderStatusService paymentOrderStatusService;
    @Mock
    private PaymentTransactionService paymentTransactionService;
    @Mock
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        // ExchangeRateService mock returns Optional.empty() for every currency
        // by default (unstubbed), so ViewPricingCalculator falls back to
        // ProfileViewPricingProperties' static table — same values these
        // tests were already written against.
        ViewPricingCalculator viewPricingCalculator = new ViewPricingCalculator(new ProfileViewPricingProperties(), mock(ExchangeRateService.class));
        walletService = new WalletService(walletRepo, txnRepo, userDetailsRepository, paymentOrderRepository, currencyRepository, paymentOrderStatusService, paymentTransactionService, viewPricingCalculator);
        ReflectionTestUtils.setField(walletService, "walletRepo", walletRepo);
        ReflectionTestUtils.setField(walletService, "txnRepo", txnRepo);
        ReflectionTestUtils.setField(walletService, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(walletService, "paymentOrderRepository", paymentOrderRepository);
        ReflectionTestUtils.setField(walletService, "currencyRepository", currencyRepository);
        ReflectionTestUtils.setField(walletService, "paymentOrderStatusService", paymentOrderStatusService);
        ReflectionTestUtils.setField(walletService, "paymentTransactionService", paymentTransactionService);
        ReflectionTestUtils.setField(walletService, "razorpayKeySecret", RAZORPAY_SECRET);
        ReflectionTestUtils.setField(walletService, "paymentServiceBaseUrl", "http://payment-service");
        ReflectionTestUtils.setField(walletService, "restTemplate", restTemplate);
    }

    private WalletService walletService;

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

    @Test
    void createWallet_ShouldThrow_WhenUserNotFound() {
        when(userDetailsRepository.findById(100L)).thenReturn(Optional.empty());
        assertThrows(WalletNotFoundException.class, () -> walletService.createWallet(100L));
        verify(walletRepo, never()).save(any());
    }

    @Test
    void createWallet_ShouldPersistWalletWithZeroBalance() {
        UserDetails user = new UserDetails();
        user.setId(100L);
        when(userDetailsRepository.findById(100L)).thenReturn(Optional.of(user));
        when(walletRepo.save(any(Wallet.class))).thenAnswer(inv -> inv.getArgument(0));
        Wallet result = walletService.createWallet(100L);
        assertThat(result.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getUserDetails()).isEqualTo(user);
    }

    private RazorpayVerifyRequestDto buildVerifyRequest(String orderId, String paymentId, String signature) {
        RazorpayVerifyRequestDto dto = new RazorpayVerifyRequestDto();
        dto.setRazorpayOrderId(orderId);
        dto.setRazorpayPaymentId(paymentId);
        dto.setRazorpaySignature(signature);
        return dto;
    }

    @Test
    void creditFromStripeWebhook_ShouldThrow_WhenPaymentAlreadyProcessed() {
        when(txnRepo.existsByGatewayPaymentId("pi_1")).thenReturn(true);
        assertThrows(DuplicatePaymentException.class, () -> walletService.creditFromStripeWebhook("sess_1", "pi_1"));
        verify(paymentOrderRepository, never()).findByGatewayOrderId(any());
    }

    @Test
    void creditFromStripeWebhook_ShouldThrow_WhenSessionNotFound() {
        when(txnRepo.existsByGatewayPaymentId("pi_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("sess_1")).thenReturn(Optional.empty());
        assertThrows(PaymentOrderNotFoundException.class, () -> walletService.creditFromStripeWebhook("sess_1", "pi_1"));
    }

    @Test
    void creditFromStripeWebhook_ShouldThrow_WhenAlreadySettled() {
        PaymentOrder order = PaymentOrder.builder().userId(100L).status("COMPLETED").amount(new BigDecimal("100")).build();
        when(txnRepo.existsByGatewayPaymentId("pi_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("sess_1")).thenReturn(Optional.of(order));
        assertThrows(DuplicatePaymentException.class, () -> walletService.creditFromStripeWebhook("sess_1", "pi_1"));
    }

    @Test
    void creditFromStripeWebhook_ShouldCreditWalletAndSaveTransaction_WhenValid() {
        PaymentOrder order = PaymentOrder.builder().userId(100L).status("PENDING").amount(new BigDecimal("75")).build();
        Wallet wallet = buildWallet(1L, "25");
        when(txnRepo.existsByGatewayPaymentId("pi_1")).thenReturn(false);
        when(paymentOrderRepository.findByGatewayOrderId("sess_1")).thenReturn(Optional.of(order));
        when(walletRepo.findByUserDetails_IdForUpdate(100L)).thenReturn(Optional.of(wallet));
        walletService.creditFromStripeWebhook("sess_1", "pi_1");
        assertThat(wallet.getBalance()).isEqualByComparingTo("100");
        assertThat(order.getStatus()).isEqualTo("COMPLETED");
        verify(walletRepo).save(wallet);
        ArgumentCaptor<WalletTransaction> txnCaptor = ArgumentCaptor.forClass(WalletTransaction.class);
        verify(txnRepo).save(txnCaptor.capture());
        assertThat(txnCaptor.getValue().getGatewayPaymentId()).isEqualTo("pi_1");
    }

    @Test
    void payFromWallet_ShouldThrow_WhenWalletNotFound() {
        when(walletRepo.findByUserDetails_IdForUpdate(100L)).thenReturn(Optional.empty());
        assertThrows(WalletNotFoundException.class, () -> walletService.payFromWallet(100L, new BigDecimal("10")));
    }

    @Test
    void payFromWallet_ShouldThrow_WhenInsufficientBalance() {
        Wallet wallet = buildWallet(1L, "5");
        when(walletRepo.findByUserDetails_IdForUpdate(100L)).thenReturn(Optional.of(wallet));
        assertThrows(InsufficientBalanceException.class, () -> walletService.payFromWallet(100L, new BigDecimal("10")));
        verify(walletRepo, never()).save(any());
    }

    @Test
    void payFromWallet_ShouldDebitAndRecordTransaction_WhenSufficientBalance() {
        Wallet wallet = buildWallet(1L, "50");
        when(walletRepo.findByUserDetails_IdForUpdate(100L)).thenReturn(Optional.of(wallet));
        when(walletRepo.findById(1L)).thenReturn(Optional.of(wallet));
        Wallet result = walletService.payFromWallet(100L, new BigDecimal("20"));
        assertThat(result.getBalance()).isEqualByComparingTo("30");
        verify(walletRepo).save(wallet);
        ArgumentCaptor<WalletTransaction> txnCaptor = ArgumentCaptor.forClass(WalletTransaction.class);
        verify(txnRepo).save(txnCaptor.capture());
        assertThat(txnCaptor.getValue().getTxnType()).isEqualTo("DEBIT");
    }

    @Test
    void getBalance_ShouldReturnZero_WhenWalletDoesNotExist() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThat(walletService.getBalance(100L)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void getBalance_ShouldReturnWalletBalance_WhenWalletExists() {
        Wallet wallet = buildWallet(1L, "77");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        assertThat(walletService.getBalance(100L)).isEqualByComparingTo("77");
    }

    @Test
    void getTransactions_ShouldReturnEmptyList_WhenWalletDoesNotExist() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThat(walletService.getTransactions(100L)).isEmpty();
        verify(txnRepo, never()).findByWalletId(any());
    }

    @Test
    void getTransactions_ShouldReturnWalletTransactions_WhenWalletExists() {
        Wallet wallet = buildWallet(1L, "10");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(txnRepo.findByWalletId(1L)).thenReturn(List.of(new WalletTransaction()));
        assertThat(walletService.getTransactions(100L)).hasSize(1);
    }

    @Test
    void initiateRecharge_ShouldThrow_WhenAmountIsNull() {
        assertThrows(InvalidRequestException.class, () -> walletService.initiateRecharge(100L, null, "razorpay", "Bearer token"));
        verify(paymentOrderRepository, never()).save(any());
    }

    @Test
    void initiateRecharge_ShouldThrow_WhenAmountIsZeroOrNegative() {
        assertThrows(InvalidRequestException.class, () -> walletService.initiateRecharge(100L, 0, "razorpay", "Bearer token"));
        assertThrows(InvalidRequestException.class, () -> walletService.initiateRecharge(100L, -5, "razorpay", "Bearer token"));
    }

    @Test
    void initiateRecharge_ShouldThrow_WhenBelowCurrencyMinimum_ForInr() {
        Wallet wallet = buildWallet(1L, "0");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        assertThrows(InvalidRequestException.class, () -> walletService.initiateRecharge(100L, 5, "razorpay", "Bearer token"));
        verify(paymentOrderRepository, never()).save(any());
    }

    @Test
    void initiateRecharge_ShouldAllow_OneUnitRecharge_ForStrongForeignCurrency() {
        Wallet wallet = buildWallet(1L, "0");
        wallet.setCurrencyCode("USD");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(restTemplate.postForObject(anyString(), any(), eq(Map.class))).thenReturn(Map.of("id", "order_usd"));

        Map<String, Object> result = walletService.initiateRecharge(100L, 1, "razorpay", "Bearer token");

        assertThat(result.get("id")).isEqualTo("order_usd");
    }

    @Test
    void initiateRecharge_ShouldThrow_WhenBelowMinimum_ForWeakForeignCurrency() {
        Wallet wallet = buildWallet(1L, "0");
        wallet.setCurrencyCode("IDR"); // minimum ~1900 per ProfileViewPricingProperties
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        assertThrows(InvalidRequestException.class, () -> walletService.initiateRecharge(100L, 1, "razorpay", "Bearer token"));
        verify(paymentOrderRepository, never()).save(any());
    }

    @Test
    void getRechargeMinimum_ShouldReturnOne_ForUsd() {
        Wallet wallet = buildWallet(1L, "0");
        wallet.setCurrencyCode("USD");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);

        Map<String, Object> result = walletService.getRechargeMinimum(100L);

        assertThat(result.get("currencyCode")).isEqualTo("USD");
        assertThat((BigDecimal) result.get("minimumAmount")).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(result.get("domesticCurrencyCode")).isEqualTo("INR");
        assertThat((BigDecimal) result.get("domesticEquivalentAmount")).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void getRechargeMinimum_ShouldReturnTen_ForInr() {
        Wallet wallet = buildWallet(1L, "0");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);

        Map<String, Object> result = walletService.getRechargeMinimum(100L);

        assertThat(result.get("currencyCode")).isEqualTo("INR");
        assertThat((BigDecimal) result.get("minimumAmount")).isEqualByComparingTo(BigDecimal.TEN);
        assertThat(result.get("domesticCurrencyCode")).isEqualTo("INR");
        assertThat((BigDecimal) result.get("domesticEquivalentAmount")).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void getWalletBalance_ShouldThrow_WhenWalletNotFound() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThrows(WalletNotFoundException.class, () -> walletService.getWalletBalance(100L));
    }

    @Test
    void getWalletBalance_ShouldFallBackToCurrencyCode_WhenCurrencyRowMissing() {
        // A missing currency reference row is a data-seeding gap, not a reason to
        // 500 a balance check — the raw code is used as the symbol instead.
        Wallet wallet = buildWallet(1L, "50");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(currencyRepository.findById("INR")).thenReturn(Optional.empty());

        WalletBalanceDTO result = walletService.getWalletBalance(100L);

        assertThat(result.currencyCode()).isEqualTo("INR");
        assertThat(result.currencySymbol()).isEqualTo("INR");
    }

    @Test
    void getWalletBalance_ShouldReturnDto_WhenWalletAndCurrencyFound() {
        Wallet wallet = buildWallet(1L, "50");
        Currency currency = new Currency();
        currency.setSymbol("\u20B9");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(currency));
        WalletBalanceDTO result = walletService.getWalletBalance(100L);
        assertThat(result.balance()).isEqualByComparingTo("50");
        assertThat(result.currencyCode()).isEqualTo("INR");
        assertThat(result.currencySymbol()).isEqualTo("\u20B9");
    }

    @Test
    void verifyAndCreditRazorpay_ShouldReturnCreditedWallet_WhenBothPhasesSucceed() {
        PaymentOrder order = PaymentOrder.builder().id(1L).userId(100L).status("PAYMENT_SUCCESS").amount(new BigDecimal("100")).build();
        Wallet wallet = buildWallet(1L, "150");
        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");
        when(paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request)).thenReturn(order);
        when(paymentTransactionService.creditWalletForOrder(1L, "pay_1")).thenReturn(wallet);
        Wallet result = walletService.verifyAndCreditRazorpay(100L, request);
        assertThat(result.getBalance()).isEqualByComparingTo("150");
        verify(paymentOrderStatusService, never()).markCreditFailed(any(), any());
    }

    @Test
    void verifyAndCreditRazorpay_ShouldSkipRefund_WhenMarkCreditFailedIsNoOp() {
        PaymentOrder order = PaymentOrder.builder().id(1L).userId(100L).status("PAYMENT_SUCCESS").amount(new BigDecimal("100")).build();
        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");
        when(paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request)).thenReturn(order);
        when(paymentTransactionService.creditWalletForOrder(1L, "pay_1")).thenThrow(new RuntimeException("DB blip"));
        when(paymentOrderStatusService.markCreditFailed(eq(1L), anyString())).thenReturn(false);
        assertThrows(PaymentVerificationException.class, () -> walletService.verifyAndCreditRazorpay(100L, request));
        verify(paymentOrderStatusService, never()).markRefundPending(any());
        verifyNoInteractions(restTemplate);
    }

    @Test
    void verifyAndCreditRazorpay_ShouldSkipRefund_WhenMarkRefundPendingIsNoOp() {
        PaymentOrder order = PaymentOrder.builder().id(1L).userId(100L).status("PAYMENT_SUCCESS").amount(new BigDecimal("100")).build();
        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");
        when(paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request)).thenReturn(order);
        when(paymentTransactionService.creditWalletForOrder(1L, "pay_1")).thenThrow(new RuntimeException("DB blip"));
        when(paymentOrderStatusService.markCreditFailed(eq(1L), anyString())).thenReturn(true);
        when(paymentOrderStatusService.markRefundPending(1L)).thenReturn(false);
        assertThrows(PaymentVerificationException.class, () -> walletService.verifyAndCreditRazorpay(100L, request));
        verifyNoInteractions(restTemplate);
    }

    @Test
    void verifyAndCreditRazorpay_ShouldRefundSuccessfully_WhenCreditFailsAndRefundGatewayReturnsId() {
        PaymentOrder order = PaymentOrder.builder().id(1L).userId(100L).status("PAYMENT_SUCCESS").amount(new BigDecimal("100")).build();
        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");
        when(paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request)).thenReturn(order);
        when(paymentTransactionService.creditWalletForOrder(1L, "pay_1")).thenThrow(new RuntimeException("DB blip"));
        when(paymentOrderStatusService.markCreditFailed(eq(1L), anyString())).thenReturn(true);
        when(paymentOrderStatusService.markRefundPending(1L)).thenReturn(true);
        when(restTemplate.postForObject(anyString(), any(), eq(Map.class))).thenReturn(Map.of("refundId", "rfnd_1"));
        assertThrows(PaymentVerificationException.class, () -> walletService.verifyAndCreditRazorpay(100L, request));
        verify(paymentOrderStatusService).markRefunded(1L, "rfnd_1");
        verify(paymentOrderStatusService, never()).markRefundFailed(any(), any());
    }

    @Test
    void verifyAndCreditRazorpay_ShouldMarkRefundFailed_WhenRefundGatewayCallThrows() {
        PaymentOrder order = PaymentOrder.builder().id(1L).userId(100L).status("PAYMENT_SUCCESS").amount(new BigDecimal("100")).build();
        RazorpayVerifyRequestDto request = buildVerifyRequest("order_1", "pay_1", "sig");
        when(paymentTransactionService.verifyAndMarkPaymentSuccess(100L, request)).thenReturn(order);
        when(paymentTransactionService.creditWalletForOrder(1L, "pay_1")).thenThrow(new RuntimeException("DB blip"));
        when(paymentOrderStatusService.markCreditFailed(eq(1L), anyString())).thenReturn(true);
        when(paymentOrderStatusService.markRefundPending(1L)).thenReturn(true);
        when(restTemplate.postForObject(anyString(), any(), eq(Map.class))).thenThrow(new RuntimeException("gateway down"));
        assertThrows(PaymentVerificationException.class, () -> walletService.verifyAndCreditRazorpay(100L, request));
        verify(paymentOrderStatusService).markRefundFailed(eq(1L), anyString());
        verify(paymentOrderStatusService, never()).markRefunded(any(), any());
    }

    @Test
    void recordPendingOrder_ShouldAutoCreateWallet_WhenNoneExists() {
        UserDetails user = new UserDetails();
        user.setId(100L);
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        when(userDetailsRepository.findById(100L)).thenReturn(Optional.of(user));
        when(walletRepo.save(any(Wallet.class))).thenAnswer(inv -> {
            Wallet w = inv.getArgument(0);
            w.setWalletId(9L);
            return w;
        });
        walletService.recordPendingOrder(100L, "order_1", new BigDecimal("50"), "INR", "RAZORPAY");
        ArgumentCaptor<PaymentOrder> captor = ArgumentCaptor.forClass(PaymentOrder.class);
        verify(paymentOrderRepository).save(captor.capture());
        assertThat(captor.getValue().getWalletId()).isEqualTo(9L);
        assertThat(captor.getValue().getStatus()).isEqualTo(Constants.ORDER_STATUS_PENDING);
    }

    @Test
    void initiateRecharge_ShouldRecordPendingOrder_WhenGatewayReturnsOrderId() {
        Wallet wallet = buildWallet(1L, "0");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(restTemplate.postForObject(anyString(), any(), eq(Map.class))).thenReturn(Map.of("id", "order_abc"));
        Map<String, Object> result = walletService.initiateRecharge(100L, 500, "razorpay", "Bearer tok");
        assertThat(result.get("id")).isEqualTo("order_abc");
        verify(paymentOrderRepository).save(any(PaymentOrder.class));
    }

    @Test
    void initiateRecharge_ShouldSurfaceGatewayErrorMessage_WhenGatewayRejectsRequest() {
        Wallet wallet = buildWallet(1L, "0");
        wallet.setCurrencyCode("USD");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        String gatewayErrorBody = "{\"message\":\"Payment provider error: currency USD is not supported\"}";
        org.springframework.web.client.HttpStatusCodeException gatewayError =
                org.springframework.web.client.HttpClientErrorException.create(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Bad Request",
                        org.springframework.http.HttpHeaders.EMPTY,
                        gatewayErrorBody.getBytes(java.nio.charset.StandardCharsets.UTF_8), null);
        when(restTemplate.postForObject(anyString(), any(), eq(Map.class))).thenThrow(gatewayError);

        InvalidRequestException thrown = org.junit.jupiter.api.Assertions.assertThrows(
                InvalidRequestException.class,
                () -> walletService.initiateRecharge(100L, 1, "razorpay", "Bearer tok"));

        assertThat(thrown.getMessage()).isEqualTo("Payment provider error: currency USD is not supported");
        verify(paymentOrderRepository, never()).save(any());
    }

    @Test
    void initiateRecharge_ShouldThrow_WhenGatewayReturnsNoOrderId() {
        Wallet wallet = buildWallet(1L, "0");
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(restTemplate.postForObject(anyString(), any(), eq(Map.class))).thenReturn(null);
        assertThrows(PaymentVerificationException.class, () -> walletService.initiateRecharge(100L, 500, "razorpay", "Bearer tok"));
        verify(paymentOrderRepository, never()).save(any());
    }
}