package com.togsyn.tech.service;

import com.togsyn.tech.entity.ContactUnlock;
import com.togsyn.tech.entity.Country;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.entity.UserDetails;
import com.togsyn.tech.entity.Wallet;
import com.togsyn.tech.entity.WalletTransaction;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.ContactUnlockRepository;
import com.togsyn.tech.repo.CurrencyRepository;
import com.togsyn.tech.repo.UserDetailsRepository;
import com.togsyn.tech.repo.WalletRepository;
import com.togsyn.tech.repo.WalletTransactionRepository;
import com.togsyn.tech.utility.ProfileViewPricingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContactUnlockServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private ContactUnlockRepository contactUnlockRepository;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private WalletTransactionRepository walletTransactionRepository;
    @Mock
    private CurrencyRepository currencyRepository;
    private ContactUnlockService service;
    private static final String RECRUITER_ID = "recruiter-1";
    private static final String CANDIDATE_ID = "candidate-1";

    @BeforeEach
    void setUp() {
        // ExchangeRateService mock returns Optional.empty() by default (unstubbed),
        // so ViewPricingCalculator falls back to the static table these tests
        // were already written against.
        ViewPricingCalculator viewPricingCalculator = new ViewPricingCalculator(new ProfileViewPricingProperties(), mock(ExchangeRateService.class));
        service = new ContactUnlockService(userDetailsRepository, contactUnlockRepository, walletRepository, walletTransactionRepository, currencyRepository, viewPricingCalculator);
        ReflectionTestUtils.setField(service, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(service, "contactUnlockRepository", contactUnlockRepository);
        ReflectionTestUtils.setField(service, "walletRepository", walletRepository);
        ReflectionTestUtils.setField(service, "walletTransactionRepository", walletTransactionRepository);
        ReflectionTestUtils.setField(service, "currencyRepository", currencyRepository);
        ReflectionTestUtils.setField(service, "viewPricingCalculator", viewPricingCalculator);
    }

    /** Domestic (India) by default — matches ProfileViewPricingProperties' domesticCountryCode. */
    private UserDetails buildUserDetails(String userId, Long id) {
        return buildUserDetails(userId, id, "IND");
    }

    private UserDetails buildUserDetails(String userId, Long id, String countryCode) {
        UserDetails u = new UserDetails();
        u.setUserId(userId);
        u.setId(id);
        Country country = new Country();
        country.setCountryCode(countryCode);
        u.setMobileCountry(country);
        return u;
    }

    private Wallet buildWallet(BigDecimal balance, String currency) {
        Wallet w = new Wallet();
        w.setBalance(balance);
        w.setCurrencyCode(currency);
        w.setWalletId(1L);
        return w;
    }

    @Test
    void unlockContact_ShouldChargeAndUnlock_WhenSufficientBalance() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(100), "INR");
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        String result = service.unlockContact(RECRUITER_ID, CANDIDATE_ID);
        assertThat(result).isEqualTo("Contact Unlocked Successfully");
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(90));
        verify(walletRepository, times(1)).save(wallet);
        verify(walletTransactionRepository).save(any(WalletTransaction.class));
        verify(contactUnlockRepository).save(any(ContactUnlock.class));
    }

    @Test
    void unlockContact_ShouldReturnAlreadyUnlocked_WhenAlreadyUnlockedBeforeCharge() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(buildUserDetails(RECRUITER_ID, 1L));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(buildUserDetails(CANDIDATE_ID, 2L));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(true);
        String result = service.unlockContact(RECRUITER_ID, CANDIDATE_ID);
        assertThat(result).isEqualTo("Already Unlocked");
        verify(walletRepository, never()).findByUserDetails_IdForUpdate(anyLong());
    }

    @Test
    void unlockContact_ShouldThrowInsufficientBalanceException_WhenBalanceTooLow() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(2), "INR");
        Currency currency = new Currency();
        currency.setSymbol("₹");
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(currency));
        assertThrows(InsufficientBalanceException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
        verify(walletRepository, never()).save(any());
    }

    @Test
    void unlockContact_ShouldFallBackToCurrencyCode_WhenCurrencyRowMissing() {
        // A missing currency reference row is a data-seeding gap, not a reason to
        // 500 the unlock flow — the raw code is used as the symbol in the message.
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(2), "INR");
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.empty());

        InsufficientBalanceException ex = assertThrows(InsufficientBalanceException.class,
                () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));

        assertThat(ex.getMessage()).contains("INR");
    }

    @Test
    void unlockContact_ShouldRefundAndReturnAlreadyUnlocked_OnConcurrentDuplicate() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L);
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L);
        Wallet wallet = buildWallet(BigDecimal.valueOf(100), "INR");
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        doThrow(new DataIntegrityViolationException("duplicate")).when(contactUnlockRepository).save(any(ContactUnlock.class));
        String result = service.unlockContact(RECRUITER_ID, CANDIDATE_ID);
        assertThat(result).isEqualTo("Already Unlocked");
        // Charged once, refunded once => two saves, final balance restored
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(100));
        verify(walletRepository, times(2)).save(wallet);
    }

    @Test
    void unlockContact_ShouldThrowUserNotFoundException_WhenRecruiterMissing() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
    }

    @Test
    void unlockContact_ShouldThrowUserNotFoundException_WhenCandidateMissing() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(buildUserDetails(RECRUITER_ID, 1L));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
    }

    @Test
    void unlockContact_ShouldThrowWalletNotFoundException_WhenWalletMissing() {
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(buildUserDetails(RECRUITER_ID, 1L));
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(buildUserDetails(CANDIDATE_ID, 2L));
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.empty());
        assertThrows(WalletNotFoundException.class, () -> service.unlockContact(RECRUITER_ID, CANDIDATE_ID));
    }

    @Test
    void unlockContact_ShouldUseStrongCurrencyCost_ForForeignRecruiterWithStrongCurrency() {
        // Foreign recruiter (non-IND) with a "strong" wallet currency (USD) —
        // priced at ProfileViewPricingProperties' >5x-domestic override (0.20,
        // i.e. 5 unlocks per unit), not the flat foreignViewerAmount (1) used
        // for other foreign currencies.
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L, "USA");
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L, "IND");
        Wallet wallet = buildWallet(BigDecimal.valueOf(5), "USD");
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        service.unlockContact(RECRUITER_ID, CANDIDATE_ID);
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(4.8)); // charged 0.20
    }

    @Test
    void unlockContact_ShouldCharge20_WhenRecruiterIndianCandidateForeign() {
        UserDetails recruiter = buildUserDetails(RECRUITER_ID, 1L, "IND");
        UserDetails candidate = buildUserDetails(CANDIDATE_ID, 2L, "USA");
        Wallet wallet = buildWallet(BigDecimal.valueOf(50), "INR");
        when(userDetailsRepository.findByUserId(RECRUITER_ID)).thenReturn(recruiter);
        when(userDetailsRepository.findByUserId(CANDIDATE_ID)).thenReturn(candidate);
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        service.unlockContact(RECRUITER_ID, CANDIDATE_ID);
        assertThat(wallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(30)); // charged 20 (domestic->foreign)
    }

    @Test
    void isContactUnlocked_ShouldReturnTrue_WhenUnlocked() {
        when(contactUnlockRepository.existsByUnlockedBy_UserIdAndTargetUser_UserId(RECRUITER_ID, CANDIDATE_ID)).thenReturn(true);
        assertThat(service.isContactUnlocked(RECRUITER_ID, CANDIDATE_ID)).isTrue();
    }
}
