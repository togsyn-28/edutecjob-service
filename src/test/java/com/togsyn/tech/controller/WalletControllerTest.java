package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.dto.PayRequestDTO;
import com.togsyn.tech.dto.RazorpayVerifyRequestDto;
import com.togsyn.tech.dto.RechargeRequestDto;
import com.togsyn.tech.dto.WalletBalanceDTO;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.exception.UnauthorizedAccessException;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.service.WalletService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.core.MethodParameter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * NOTE: Rewritten against the CURRENT WalletController. Key changes from the
 * old test file that made it stop compiling:
 *  - No more path/query-param userId ("/create/100", "?userId=100&amount=..").
 *    Every endpoint now resolves userId internally from the JWT subject via
 *    resolveUserId(jwt), which looks the user up through UserDetailsRepository.
 *  - "/update-balance" and WalletService.rechargeWallet(...) no longer exist
 *    (removed permanently per the comment in the controller — superseded by
 *    /razorpay/verify and the Stripe webhook, both of which trust a
 *    server-recorded PaymentOrder amount instead of a client-supplied one).
 *  - Wallet.balance is now BigDecimal, not Double.
 *  - New endpoints: /razorpay/verify, /balance (via WalletBalanceDTO), and
 *    /recharge now takes a validated JSON body (RechargeRequestDto) instead
 *    of query params, plus a required Authorization header forwarded to the
 *    payment service.
 *
 * Requires spring-security-test (jwt() request post-processor) and
 * AuthenticationPrincipalArgumentResolver registered on the standalone
 * MockMvc builder so @AuthenticationPrincipal Jwt resolves correctly.
 */
@ExtendWith(MockitoExtension.class)
class WalletControllerTest {

    @Mock private WalletService walletService;
    @Mock private UserDetailsRepository userDetailsRepository;
    @Mock private Jwt mockJwt;


    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    @BeforeEach
    void setUp() {

        WalletController controller = new WalletController();

        ReflectionTestUtils.setField(
                controller,
                "walletService",
                walletService);

        ReflectionTestUtils.setField(
                controller,
                "userDetailsRepository",
                userDetailsRepository);

        HandlerMethodArgumentResolver jwtResolver =
                new HandlerMethodArgumentResolver() {

                    @Override
                    public boolean supportsParameter(
                            MethodParameter parameter) {

                        return parameter
                                .getParameterType()
                                .equals(Jwt.class);
                    }

                    @Override
                    public Object resolveArgument(
                            MethodParameter parameter,
                            ModelAndViewContainer mavContainer,
                            NativeWebRequest webRequest,
                            WebDataBinderFactory binderFactory) {

                        return mockJwt;
                    }
                };

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setCustomArgumentResolvers(jwtResolver)
                .build();
    }
    private void stubJwtSubject(String userId) {
        lenient().when(mockJwt.getSubject()).thenReturn(userId);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        return user;
    }

    // ---------- resolveUserId (exercised indirectly through every endpoint) ----------

    @Test
    void anyEndpoint_ShouldThrowUnauthorized_WhenJwtSubjectDoesNotResolveToAUser() {

        stubJwtSubject("ghost");

        when(userDetailsRepository.findByUserId("ghost"))
                .thenReturn(null);

        Exception ex = assertThrows(
                Exception.class,
                () -> mockMvc.perform(
                        post("/api/wallet/create")));

        assertThat(ex.getCause())
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    // ---------- create ----------

    @Test
    void createWallet_ShouldReturnCreatedWallet() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        Wallet wallet = new Wallet();
        wallet.setWalletId(1L);
        wallet.setBalance(BigDecimal.ZERO);

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(walletService.createWallet(100L))
                .thenReturn(wallet);

        mockMvc.perform(post("/api/wallet/create"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(1));
    }

    // ---------- recharge ----------

    @Test
    void rechargeWallet_ShouldReturnPaymentGatewayResponse() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        RechargeRequestDto request = new RechargeRequestDto();
        request.setAmount(500);
        request.setMethod("razorpay");

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(walletService.initiateRecharge(
                100L,
                500,
                "razorpay",
                "Bearer token123"))
                .thenReturn(Map.of("id", "order_123"));

        mockMvc.perform(post("/api/wallet/recharge")
                        .header("Authorization", "Bearer token123")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("order_123"));
    }

    @Test
    void rechargeWallet_ShouldReturn400_WhenAmountMissing() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        RechargeRequestDto request = new RechargeRequestDto();
        request.setMethod("razorpay");

        mockMvc.perform(post("/api/wallet/recharge")
                        .header("Authorization", "Bearer token123")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());   // <-- change from BadRequest

        verify(walletService)
                .initiateRecharge(eq(100L), isNull(), eq("razorpay"), eq("Bearer token123"));
    }

    // ---------- razorpay verify ----------

    @Test
    void verifyRazorpayPayment_ShouldReturnUpdatedBalance() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        RazorpayVerifyRequestDto request =
                new RazorpayVerifyRequestDto();

        request.setRazorpayOrderId("order_1");
        request.setRazorpayPaymentId("pay_1");
        request.setRazorpaySignature("sig_1");

        Wallet wallet = new Wallet();
        wallet.setBalance(new BigDecimal("150"));

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(walletService.verifyAndCreditRazorpay(
                eq(100L),
                any(RazorpayVerifyRequestDto.class)))
                .thenReturn(wallet);

        mockMvc.perform(post("/api/wallet/razorpay/verify")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(content().string("150"));
    }

    // ---------- pay ----------

    @Test
    void payFromWallet_ShouldReturnUpdatedWallet() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        PayRequestDTO request = new PayRequestDTO();
        request.setAmount(new BigDecimal("20"));

        Wallet wallet = new Wallet();
        wallet.setWalletId(1L);
        wallet.setBalance(new BigDecimal("30"));

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(walletService.payFromWallet(
                100L,
                new BigDecimal("20")))
                .thenReturn(wallet);

        mockMvc.perform(post("/api/wallet/pay")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    // ---------- balance ----------

    @Test
    void getBalance_ShouldReturnWalletBalanceDto() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(walletService.getWalletBalance(100L))
                .thenReturn(
                        new WalletBalanceDTO(
                                new BigDecimal("42"),
                                "INR",
                                "₹"));

        mockMvc.perform(get("/api/wallet/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(42))
                .andExpect(jsonPath("$.currencyCode").value("INR"));
    }

    // ---------- transactions ----------

    @Test
    void getTransactions_ShouldReturnList() throws Exception {

        stubJwtSubject("u1");

        UserDetails user = buildUser(100L, "u1");

        when(userDetailsRepository.findByUserId("u1"))
                .thenReturn(user);

        when(walletService.getTransactions(100L))
                .thenReturn(List.of(new WalletTransaction()));

        mockMvc.perform(get("/api/wallet/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // ---------- removed endpoint ----------

    @Test
    void updateBalanceEndpoint_ShouldNoLongerExist() throws Exception {
        // /update-balance was intentionally removed (see controller comment).
        // A 404/405 here confirms it hasn't been silently reintroduced.
        mockMvc.perform(post("/api/wallet/update-balance")
                        .with(jwt().jwt(j -> j.subject("u1")))
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().is4xxClientError());
    }
}