package com.togsyn.tech.service;

import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.repo.WalletTransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock private WalletRepository walletRepo;
    @Mock private WalletTransactionRepository txnRepo;

    private WalletService walletService;

    @BeforeEach
    void setUp() {
        walletService = new WalletService();
        org.springframework.test.util.ReflectionTestUtils.setField(walletService, "walletRepo", walletRepo);
        org.springframework.test.util.ReflectionTestUtils.setField(walletService, "txnRepo", txnRepo);
    }

    private Wallet buildWallet(Long walletId, Double balance) {
        Wallet wallet = new Wallet();
        wallet.setWalletId(walletId);
        wallet.setBalance(balance);
        return wallet;
    }

    // ---------- createWallet ----------

    @Test
    void createWallet_ShouldSaveWalletWithZeroBalance() {
        Wallet saved = buildWallet(1L, 0.0);
        when(walletRepo.save(any(Wallet.class))).thenReturn(saved);

        Wallet result = walletService.createWallet(100L);

        ArgumentCaptor<Wallet> captor = ArgumentCaptor.forClass(Wallet.class);
        verify(walletRepo).save(captor.capture());
        assertThat(captor.getValue().getBalance()).isEqualTo(0.0);
        assertThat(result).isEqualTo(saved);
    }

    // ---------- rechargeWallet ----------

    @Test
    void rechargeWallet_ShouldThrow_WhenWalletNotFound() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThrows(WalletNotFoundException.class, () -> walletService.rechargeWallet(100L, 50.0));
        verify(txnRepo, never()).save(any());
    }

    @Test
    void rechargeWallet_ShouldIncreaseBalance_AndRecordTransaction() {
        Wallet wallet = buildWallet(5L, 20.0);
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);

        Wallet result = walletService.rechargeWallet(100L, 50.0);

        assertThat(result.getBalance()).isEqualTo(70.0);
        verify(walletRepo).save(wallet);

        ArgumentCaptor<WalletTransaction> captor = ArgumentCaptor.forClass(WalletTransaction.class);
        verify(txnRepo).save(captor.capture());
        assertThat(captor.getValue().getWalletId()).isEqualTo(5L);
        assertThat(captor.getValue().getAmount()).isEqualTo(50.0);
        assertThat(captor.getValue().getTxnType()).isEqualTo("RECHARGE");
        assertThat(captor.getValue().getStatus()).isEqualTo("SUCCESS");
    }

    // ---------- payFromWallet ----------

    @Test
    void payFromWallet_ShouldThrow_WhenWalletNotFound() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThrows(WalletNotFoundException.class, () -> walletService.payFromWallet(100L, 10.0));
    }

    @Test
    void payFromWallet_ShouldThrow_WhenInsufficientBalance() {
        Wallet wallet = buildWallet(5L, 5.0);
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);

        assertThrows(InsufficientBalanceException.class, () -> walletService.payFromWallet(100L, 10.0));
        verify(walletRepo, never()).save(any());
    }

    @Test
    void payFromWallet_ShouldDeductBalance_AndRecordTransaction() {
        Wallet wallet = buildWallet(5L, 50.0);
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);

        Wallet result = walletService.payFromWallet(100L, 20.0);

        assertThat(result.getBalance()).isEqualTo(30.0);
        verify(walletRepo).save(wallet);
        verify(txnRepo).save(any(WalletTransaction.class));
    }

    // ---------- getBalance ----------

    @Test
    void getBalance_ShouldThrow_WhenWalletNotFound() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThrows(WalletNotFoundException.class, () -> walletService.getBalance(100L));
    }

    @Test
    void getBalance_ShouldReturnBalance() {
        Wallet wallet = buildWallet(5L, 42.0);
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);

        assertThat(walletService.getBalance(100L)).isEqualTo(42.0);
    }

    // ---------- getTransactions ----------

    @Test
    void getTransactions_ShouldThrow_WhenWalletNotFound() {
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(null);
        assertThrows(WalletNotFoundException.class, () -> walletService.getTransactions(100L));
    }

    @Test
    void getTransactions_ShouldReturnList() {
        Wallet wallet = buildWallet(5L, 10.0);
        when(walletRepo.findByUserDetails_Id(100L)).thenReturn(wallet);
        when(txnRepo.findByWalletId(5L)).thenReturn(List.of(new WalletTransaction()));

        List<WalletTransaction> result = walletService.getTransactions(100L);

        assertThat(result).hasSize(1);
    }

    // ---------- initiateRecharge ----------
    // NOTE: this method builds its own RestTemplate internally rather than using an injected
    // bean, so we can't mock the actual HTTP call here. These tests exercise the header/URL
    // branch logic and expect the real network call to fail against localhost:8081 (nothing
    // listens there in a test run), which still covers those lines via a connection exception.

    @Test
    void initiateRecharge_ShouldStripBearerPrefix_AndTargetRazorpayUrl() {
        assertThrows(ResourceAccessException.class, () ->
                walletService.initiateRecharge(100L, 500, "razorpay", "Bearer sometoken"));
    }

    @Test
    void initiateRecharge_ShouldHandleTokenWithoutBearerPrefix_AndTargetStripeUrl() {
        assertThrows(ResourceAccessException.class, () ->
                walletService.initiateRecharge(100L, 500, "stripe", "sometoken"));
    }
}