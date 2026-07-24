package com.togsyn.tech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.service.WalletService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class WalletControllerTest {

    @Mock
    private WalletService walletService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        WalletController controller = new WalletController();
        org.springframework.test.util.ReflectionTestUtils.setField(controller, "walletService", walletService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void createWallet_ShouldReturnCreatedWallet() throws Exception {
        Wallet wallet = new Wallet();
        wallet.setWalletId(1L);
        wallet.setBalance(0.0);
        when(walletService.createWallet(100L)).thenReturn(wallet);

        mockMvc.perform(post("/api/wallet/create/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(1))
                .andExpect(jsonPath("$.balance").value(0.0));
    }

    @Test
    void rechargeWallet_ShouldReturnPaymentResponse() throws Exception {
        Map<String, Object> paymentResponse = Map.of("orderId", "order_123");
        when(walletService.initiateRecharge(100L, 500, "razorpay", "Bearer token123"))
                .thenReturn(paymentResponse);

        mockMvc.perform(post("/api/wallet/recharge")
                        .header("Authorization", "Bearer token123")
                        .param("userId", "100")
                        .param("amount", "500")
                        .param("method", "razorpay"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value("order_123"));
    }

    @Test
    void payFromWallet_ShouldReturnUpdatedWallet() throws Exception {
        Wallet wallet = new Wallet();
        wallet.setWalletId(1L);
        wallet.setBalance(30.0);
        when(walletService.payFromWallet(100L, 20.0)).thenReturn(wallet);

        mockMvc.perform(post("/api/wallet/pay")
                        .param("userId", "100")
                        .param("amount", "20.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(30.0));
    }

    @Test
    void getBalance_ShouldReturnBalance() throws Exception {
        when(walletService.getBalance(100L)).thenReturn(42.0);

        mockMvc.perform(get("/api/wallet/balance/100"))
                .andExpect(status().isOk())
                .andExpect(content().string("42.0"));
    }

    @Test
    void getTransactions_ShouldReturnList() throws Exception {
        when(walletService.getTransactions(100L)).thenReturn(List.of(new WalletTransaction()));

        mockMvc.perform(get("/api/wallet/transactions/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void updateBalance_ShouldReturnSuccessMessage() throws Exception {
        Map<String, Object> payload = Map.of("userId", 100, "amount", 50.0);
        doReturn(new Wallet()).when(walletService).rechargeWallet(100L, 50.0);

        mockMvc.perform(post("/api/wallet/update-balance")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(content().string("Balance updated after payment success"));

        verify(walletService).rechargeWallet(100L, 50.0);
    }
}
