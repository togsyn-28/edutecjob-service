package com.togsyn.tech.service;

import com.togsyn.tech.dto.ProfileViewResponseDTO;
import com.togsyn.tech.dto.UserDetailsDTO;
import com.togsyn.tech.dto.ViewCostResponseDTO;
import com.togsyn.tech.entity.*;
import com.togsyn.tech.entity.Currency;
import com.togsyn.tech.exception.InsufficientBalanceException;
import com.togsyn.tech.exception.UserNotFoundException;
import com.togsyn.tech.exception.WalletNotFoundException;
import com.togsyn.tech.repo.*;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileViewServiceTest {

    @Mock
    private UserDetailsRepository userDetailsRepository;
    @Mock
    private WalletRepository walletRepository;
    @Mock
    private WalletService walletService;
    @Mock
    private ContactUnlockRepository contactUnlockRepository;
    @Mock
    private CurrencyRepository currencyRepository;
    @Mock
    private ViewCountRepository viewCountRepository;
    @Mock
    private NotificationRepository userNotificationRepository;
    @Mock
    private UserQueryService userQueryService;
    private ProfileViewService profileViewService;
    @Mock
    private ProfileViewPricingProperties viewPricingProperties;

    @BeforeEach
    void setUp() {
        // ExchangeRateService mock returns Optional.empty() by default (unstubbed),
        // so ViewPricingCalculator falls back to the static table these tests
        // were already written against.
        ViewPricingCalculator viewPricingCalculator = new ViewPricingCalculator(new ProfileViewPricingProperties(), mock(ExchangeRateService.class));
        profileViewService = new ProfileViewService(userDetailsRepository, walletRepository, walletService, contactUnlockRepository, currencyRepository, viewCountRepository, userNotificationRepository, viewPricingProperties, userQueryService, viewPricingCalculator);
        ReflectionTestUtils.setField(profileViewService, "userDetailsRepository", userDetailsRepository);
        ReflectionTestUtils.setField(profileViewService, "walletRepository", walletRepository);
        ReflectionTestUtils.setField(profileViewService, "walletService", walletService);
        ReflectionTestUtils.setField(profileViewService, "contactUnlockRepository", contactUnlockRepository);
        ReflectionTestUtils.setField(profileViewService, "currencyRepository", currencyRepository);
        ReflectionTestUtils.setField(profileViewService, "viewCountRepository", viewCountRepository);
        ReflectionTestUtils.setField(profileViewService, "userNotificationRepository", userNotificationRepository);
        ReflectionTestUtils.setField(profileViewService, "viewPricingProperties", new ProfileViewPricingProperties());
        ReflectionTestUtils.setField(profileViewService, "userQueryService", userQueryService);
        ReflectionTestUtils.setField(profileViewService, "viewPricingCalculator", viewPricingCalculator);
    }

    private UserDetails buildUser(Long id, String userId) {
        UserDetails user = new UserDetails();
        user.setId(id);
        user.setUserId(userId);
        user.setEmail(userId + "@example.com");
        return user;
    }

    private UserDetails buildUserWithMobileCountry(Long id, String userId, String countryCode) {
        UserDetails user = buildUser(id, userId);
        Country country = new Country();
        country.setCountryCode(countryCode);
        user.setMobileCountry(country);
        return user;
    }

    private Wallet buildWallet(String balance) {
        Wallet wallet = new Wallet();
        wallet.setBalance(new BigDecimal(balance));
        wallet.setCurrencyCode("INR");
        return wallet;
    }

    /**
     * Stubs UserQueryService.mapToUserDTO for the given target — replaces the
     * old modelMapper-based stubMapping helper now that DTO mapping lives in
     * UserQueryService. enrichAddressNames is void and left unstubbed on purpose;
     * Mockito no-ops it, which is fine since these tests don't assert on address enrichment.
     */
    private void stubMapping(UserDetails target) {
        when(userQueryService.mapToUserDTO(eq(target))).thenReturn(new UserDetailsDTO());
    }
    // ---------- viewUserProfile ----------

    @Test
    void viewUserProfile_ShouldSkipCharge_WhenSelfView() {
        UserDetails self = buildUser(1L, "u1");
        when(userDetailsRepository.findByUserId("u1")).thenReturn(self);
        stubMapping(self);
        ProfileViewResponseDTO resp = profileViewService.viewUserProfile("u1", "u1");
        assertThat(resp.getAmountCharged()).isNull();
        assertThat(resp.isAlreadyUnlocked()).isFalse();
        verify(walletRepository, never()).findByUserDetails_IdForUpdate(any());
        verify(contactUnlockRepository, never()).save(any());
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenViewerNotFound() {
        when(userDetailsRepository.findByUserId("v1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> profileViewService.viewUserProfile("v1", "t1"));
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenTargetNotFound() {
        UserDetails viewer = buildUser(1L, "v1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> profileViewService.viewUserProfile("v1", "t1"));
    }

    @Test
    void viewUserProfile_ShouldSkipCharge_WhenAlreadyUnlocked() {
        UserDetails viewer = buildUser(1L, "v1");
        UserDetails target = buildUser(2L, "t1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(true);
        stubMapping(target);
        ProfileViewResponseDTO resp = profileViewService.viewUserProfile("v1", "t1");
        assertThat(resp.isAlreadyUnlocked()).isTrue();
        assertThat(resp.getAmountCharged()).isNull();
        verify(walletRepository, never()).findByUserDetails_IdForUpdate(any());
        verify(contactUnlockRepository, never()).save(any());
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenWalletNotFound() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.empty());
        assertThrows(WalletNotFoundException.class, () -> profileViewService.viewUserProfile("v1", "t1"));
    }

    @Test
    void viewUserProfile_ShouldCharge10_WhenBothIndianAndSufficientBalance() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("50");
        Currency inr = new Currency();
        inr.setSymbol("₹");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(inr));
        stubMapping(target);
        ProfileViewResponseDTO resp = profileViewService.viewUserProfile("v1", "t1");
        assertThat(wallet.getBalance()).isEqualByComparingTo("40");
        assertThat(resp.getAmountCharged()).isEqualByComparingTo("10");
        verify(walletRepository).save(wallet);
        verify(walletService).createTransaction(any(), eq(new BigDecimal("10")), eq("CONTACT_UNLOCK"), eq("SUCCESS"));
        verify(viewCountRepository).save(any(ViewCount.class));
        verify(contactUnlockRepository).save(any(ContactUnlock.class));
    }

    @Test
    void viewUserProfile_ShouldFallBackToCurrencyCode_WhenCurrencyRowMissing() {
        // A missing currency reference row is a data-seeding gap, not a reason to
        // 500 the profile-unlock flow — the raw code is used as the symbol instead.
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("50");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.empty());
        stubMapping(target);

        ProfileViewResponseDTO resp = profileViewService.viewUserProfile("v1", "t1");

        assertThat(resp.getCurrencySymbol()).isEqualTo("INR");
    }

    @Test
    void viewUserProfile_ShouldCharge20_WhenViewerIndianTargetForeign() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "USA");
        Wallet wallet = buildWallet("50");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("INR")).thenReturn(Optional.of(new Currency()));
        stubMapping(target);
        profileViewService.viewUserProfile("v1", "t1");
        assertThat(wallet.getBalance()).isEqualByComparingTo("30");
    }

    @Test
    void viewUserProfile_ShouldChargeStrongCurrencyRate_WhenViewerForeignWithUsdWallet() {
        // USD is a ">5x domestic" currency in ProfileViewPricingProperties'
        // fallback table (0.20/unlock, i.e. 5 unlocks per unit), not the flat
        // foreignViewerAmount (1) used for other foreign currencies.
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "USA");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("10");
        wallet.setCurrencyCode("USD");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(new Currency()));
        stubMapping(target);
        profileViewService.viewUserProfile("v1", "t1");
        assertThat(wallet.getBalance()).isEqualByComparingTo("9.80");
    }

    @Test
    void viewUserProfile_ShouldChargeFlatForeignRate_WhenViewerForeignWithNonTableCurrency() {
        // A currency not in currencyAmountOverrides falls back to foreignViewerAmount (1).
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "USA");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("10");
        wallet.setCurrencyCode("XYZ");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById("XYZ")).thenReturn(Optional.of(new Currency()));
        stubMapping(target);
        profileViewService.viewUserProfile("v1", "t1");
        assertThat(wallet.getBalance()).isEqualByComparingTo("9");
    }

    @Test
    void viewUserProfile_ShouldThrow_WhenInsufficientBalance() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("5");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        assertThrows(InsufficientBalanceException.class, () -> profileViewService.viewUserProfile("v1", "t1"));
        verify(walletRepository, never()).save(any());
        verify(contactUnlockRepository, never()).save(any());
    }

    @Test
    void viewUserProfile_ShouldTriggerLowBalanceNotification_WhenBalanceDropsBelowThreshold() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("15"); // drops to 5, which is >0 and <=50
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet));
        when(currencyRepository.findById(any())).thenReturn(Optional.of(new Currency()));
        when(userNotificationRepository.existsByReceiverAndFlagAndMessageContaining(viewer, "N", "wallet balance is low")).thenReturn(false);
        stubMapping(target);
        profileViewService.viewUserProfile("v1", "t1");
        verify(userNotificationRepository).save(any(UserNotification.class));
    }

    @Test
    void viewUserProfile_ShouldRefundAndReturnAlreadyUnlocked_OnConcurrentDuplicateUnlock() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        Wallet wallet = buildWallet("50");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        when(contactUnlockRepository.save(any(ContactUnlock.class))).thenThrow(new DataIntegrityViolationException("duplicate unique key"));
        // refund (REQUIRES_NEW) re-fetches the wallet for update again
        Wallet walletForRefund = buildWallet("40");
        when(walletRepository.findByUserDetails_IdForUpdate(1L)).thenReturn(Optional.of(wallet)).thenReturn(Optional.of(walletForRefund));
        UserDetailsDTO mappedDto = new UserDetailsDTO();
        when(userQueryService.mapToUserDTO(any(UserDetails.class))).thenReturn(mappedDto);
        ProfileViewResponseDTO resp = profileViewService.viewUserProfile("v1", "t1");
        assertThat(resp.isAlreadyUnlocked()).isTrue();
        verify(viewCountRepository, never()).save(any());
    }
    // ---------- getViewCost ----------

    @Test
    void getViewCost_ShouldReturnZero_WhenSelfView() {
        ViewCostResponseDTO result = profileViewService.getViewCost("u1", "u1");
        assertThat(result.getAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.isAlreadyUnlocked()).isTrue();
    }

    @Test
    void getViewCost_ShouldReturnZero_WhenAlreadyUnlocked() {
        UserDetails viewer = buildUser(1L, "v1");
        UserDetails target = buildUser(2L, "t1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(true);
        ViewCostResponseDTO result = profileViewService.getViewCost("v1", "t1");
        assertThat(result.getAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.isAlreadyUnlocked()).isTrue();
    }

    @Test
    void getViewCost_ShouldReturn10_WhenBothIndianAndNotUnlocked() {
        UserDetails viewer = buildUserWithMobileCountry(1L, "v1", "IND");
        UserDetails target = buildUserWithMobileCountry(2L, "t1", "IND");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(userDetailsRepository.findByUserId("t1")).thenReturn(target);
        when(contactUnlockRepository.existsByUnlockedByAndTargetUser(viewer, target)).thenReturn(false);
        ViewCostResponseDTO result = profileViewService.getViewCost("v1", "t1");
        assertThat(result.getAmount()).isEqualByComparingTo("10");
        assertThat(result.isAlreadyUnlocked()).isFalse();
    }
    // ---------- getViewsMade ----------

    @Test
    void getViewsMade_ShouldThrow_WhenViewerNotFound() {
        when(userDetailsRepository.findByUserId("v1")).thenReturn(null);
        assertThrows(UserNotFoundException.class, () -> profileViewService.getViewsMade("v1"));
    }

    @Test
    void getViewsMade_ShouldReturnCount() {
        UserDetails viewer = buildUser(1L, "v1");
        when(userDetailsRepository.findByUserId("v1")).thenReturn(viewer);
        when(viewCountRepository.countByViewer(viewer)).thenReturn(7L);
        assertThat(profileViewService.getViewsMade("v1")).isEqualTo(7L);
    }
}
