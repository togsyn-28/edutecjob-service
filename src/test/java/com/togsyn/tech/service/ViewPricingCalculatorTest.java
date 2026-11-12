package com.togsyn.tech.service;

import com.togsyn.tech.utility.ProfileViewPricingProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ViewPricingCalculatorTest {

    @Mock
    private ExchangeRateService exchangeRateService;

    private final ProfileViewPricingProperties pricingProperties = new ProfileViewPricingProperties();

    private ViewPricingCalculator calculator() {
        return new ViewPricingCalculator(pricingProperties, exchangeRateService);
    }

    // ---------- calculateCost — domestic viewer ----------

    @Test
    void calculateCost_ShouldReturnDomesticToDomestic_WhenBothIndian() {
        assertThat(calculator().calculateCost("IND", "IND", null)).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void calculateCost_ShouldReturnDomesticToForeign_WhenViewerIndianTargetForeign() {
        assertThat(calculator().calculateCost("IND", "USA", null)).isEqualByComparingTo(BigDecimal.valueOf(20));
    }

    // ---------- getForeignUnlockCost — live rate available ----------

    @Test
    void getForeignUnlockCost_ShouldChargeFlat0_20_WhenLiveRateIsMoreThan5xDomestic() {
        // 1 USD = ₹83, well over 5x the ₹10 domestic rate (₹50 threshold)
        when(exchangeRateService.getInrValuePerUnit("USD")).thenReturn(Optional.of(BigDecimal.valueOf(83)));
        assertThat(calculator().getForeignUnlockCost("USD")).isEqualByComparingTo(new BigDecimal("0.20"));
    }

    @Test
    void getForeignUnlockCost_ShouldChargeProportionalAmount_WhenLiveRateIsWeak() {
        // 1 unit = ₹2 → to match the ₹10 domestic rate, need 5 units per unlock
        when(exchangeRateService.getInrValuePerUnit("WEAK")).thenReturn(Optional.of(BigDecimal.valueOf(2)));
        assertThat(calculator().getForeignUnlockCost("WEAK")).isEqualByComparingTo(BigDecimal.valueOf(5));
    }

    // ---------- getForeignUnlockCost — no live rate, falls back to static table ----------

    @Test
    void getForeignUnlockCost_ShouldFallBackToStaticTable_WhenNoLiveRateCached() {
        when(exchangeRateService.getInrValuePerUnit("USD")).thenReturn(Optional.empty());
        assertThat(calculator().getForeignUnlockCost("USD")).isEqualByComparingTo(new BigDecimal("0.20"));
    }

    @Test
    void getForeignUnlockCost_ShouldFallBackToFlatDefault_ForUnknownCurrencyWithNoLiveRate() {
        when(exchangeRateService.getInrValuePerUnit("XYZ")).thenReturn(Optional.empty());
        assertThat(calculator().getForeignUnlockCost("XYZ")).isEqualByComparingTo(BigDecimal.ONE);
    }

    // ---------- getMinimumRechargeAmount ----------

    @Test
    void getMinimumRechargeAmount_ShouldReturnTen_ForInr() {
        assertThat(calculator().getMinimumRechargeAmount("INR")).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void getMinimumRechargeAmount_ShouldReturnTen_ForNullCurrency() {
        assertThat(calculator().getMinimumRechargeAmount(null)).isEqualByComparingTo(BigDecimal.TEN);
    }

    @Test
    void getMinimumRechargeAmount_ShouldRoundUpToWholeUnit_ForStrongLiveRateCurrency() {
        when(exchangeRateService.getInrValuePerUnit("USD")).thenReturn(Optional.of(BigDecimal.valueOf(83)));
        // cost per unlock = 0.20 -> ceiling -> max(1) = 1
        assertThat(calculator().getMinimumRechargeAmount("USD")).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    void getMinimumRechargeAmount_ShouldRoundUpToWholeUnit_ForWeakLiveRateCurrency() {
        // 1 unit = ₹0.10 -> cost per unlock = 10/0.10 = 100 units
        when(exchangeRateService.getInrValuePerUnit("WEAK")).thenReturn(Optional.of(new BigDecimal("0.10")));
        assertThat(calculator().getMinimumRechargeAmount("WEAK")).isEqualByComparingTo(BigDecimal.valueOf(100));
    }
}
