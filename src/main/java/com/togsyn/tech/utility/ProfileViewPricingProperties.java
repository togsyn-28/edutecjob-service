package com.togsyn.tech.utility;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

import static java.util.Map.entry;

@Component
@ConfigurationProperties(prefix = "profile-view.pricing")
@Data
public class ProfileViewPricingProperties {

    private String domesticCountryCode = "IND";
    private BigDecimal domesticToDomesticAmount = BigDecimal.TEN;
    private BigDecimal domesticToForeignAmount = BigDecimal.valueOf(20);

    /**
     * FALLBACK ONLY. Primary pricing now comes from ExchangeRateService's
     * live INR rates via ViewPricingCalculator.getForeignUnlockCost() — this
     * static snapshot is used only when no live rate is cached for a given
     * currency (feed unreachable, or a currency it doesn't cover). Kept
     * roughly aligned with the live-rate rule (>5x domestic ⇒ 0.20/unlock,
     * i.e. 5 unlocks per unit; everything else ⇒ ~₹10-equivalent per
     * unlock) so the fallback doesn't produce a jarring price jump if it
     * ever kicks in. currencyAmountOverrides is keyed by ISO currency code;
     * any currency not listed here falls back further to foreignViewerAmount.
     */
    private BigDecimal foreignViewerAmount = BigDecimal.ONE;

    private Map<String, BigDecimal> currencyAmountOverrides = Map.ofEntries(
            // >5x domestic rate — 5 unlocks per unit
            entry("USD", new BigDecimal("0.20")),
            entry("EUR", new BigDecimal("0.20")),
            entry("GBP", new BigDecimal("0.20")),
            entry("CHF", new BigDecimal("0.20")),
            entry("BHD", new BigDecimal("0.20")),
            entry("BSD", new BigDecimal("0.20")),
            entry("AUD", new BigDecimal("0.20")),
            entry("CAD", new BigDecimal("0.20")),
            entry("SGD", new BigDecimal("0.20")),
            entry("NZD", new BigDecimal("0.20")),
            entry("AZN", new BigDecimal("0.20")),
            // Everything else — approximate ₹10-equivalent floor
            entry("AED", new BigDecimal("0.45")),
            entry("AFN", new BigDecimal("9")),
            entry("ALL", new BigDecimal("11")),
            entry("AMD", new BigDecimal("48")),
            entry("AOA", new BigDecimal("111")),
            entry("ARS", new BigDecimal("118")),
            entry("BDT", new BigDecimal("14")),
            entry("BRL", new BigDecimal("0.70")),
            entry("CNY", new BigDecimal("0.87")),
            entry("DKK", new BigDecimal("0.83")),
            entry("DZD", new BigDecimal("16")),
            entry("EGP", new BigDecimal("6")),
            entry("IDR", new BigDecimal("1900")),
            entry("JPY", new BigDecimal("18")),
            entry("LKR", new BigDecimal("36")),
            entry("MXN", new BigDecimal("2")),
            entry("MYR", new BigDecimal("0.56")),
            entry("NGN", new BigDecimal("192")),
            entry("PKR", new BigDecimal("33")),
            entry("RUB", new BigDecimal("12")),
            entry("SAR", new BigDecimal("0.45")),
            entry("SEK", new BigDecimal("1.27")),
            entry("ZAR", new BigDecimal("2.22")),
            entry("BTN", new BigDecimal("10"))
    );

    private BigDecimal lowBalanceThreshold = BigDecimal.valueOf(50);

    /** Cost per unlock for a foreign viewer holding the given wallet currency. */
    public BigDecimal getForeignAmountForCurrency(String currencyCode) {
        if (currencyCode == null) {
            return foreignViewerAmount;
        }
        return currencyAmountOverrides.getOrDefault(currencyCode.toUpperCase(), foreignViewerAmount);
    }
}
