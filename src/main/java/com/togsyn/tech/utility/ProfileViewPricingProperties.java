package com.togsyn.tech.utility;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
     * Charge per unlock for a foreign viewer, in units of THEIR OWN wallet
     * currency — not a currency conversion at charge time, just "N units of
     * whatever they hold." Two tiers:
     *  - "Strong" currencies (USD/EUR/GBP/CHF/BHD/BSD) intentionally charge a
     *    premium relative to the ₹10 domestic rate (~0.50 units ≈ ₹35-45
     *    depending on the currency) — a deliberate international-pricing
     *    choice, not a bug.
     *  - Every other currency is priced so 1 unlock costs roughly the same
     *    real value as the ₹10 domestic rate, computed from a one-time
     *    snapshot of approximate exchange rates below (NOT a live FX feed —
     *    will drift out of date; revisit periodically). Without this, wallet
     *    currencies worth a fraction of a rupee per unit (JPY, IDR, NGN,
     *    PKR, LKR, RUB, BTN, ...) would make unlocks nearly free.
     * currencyAmountOverrides is keyed by ISO currency code; any currency
     * not listed here falls back to foreignViewerAmount.
     */
    private BigDecimal foreignViewerAmount = BigDecimal.ONE;

    private Map<String, BigDecimal> currencyAmountOverrides = Map.ofEntries(
            // Strong currencies — intentional premium tier
            entry("USD", new BigDecimal("0.50")),
            entry("EUR", new BigDecimal("0.50")),
            entry("GBP", new BigDecimal("0.50")),
            entry("CHF", new BigDecimal("0.50")),
            entry("BHD", new BigDecimal("0.50")),
            entry("BSD", new BigDecimal("0.50")),
            // Everything else — approximate ₹10-equivalent floor
            entry("AED", new BigDecimal("0.45")),
            entry("AFN", new BigDecimal("9")),
            entry("ALL", new BigDecimal("11")),
            entry("AMD", new BigDecimal("48")),
            entry("AOA", new BigDecimal("111")),
            entry("ARS", new BigDecimal("118")),
            entry("AUD", new BigDecimal("0.18")),
            entry("AZN", new BigDecimal("0.20")),
            entry("BDT", new BigDecimal("14")),
            entry("BRL", new BigDecimal("0.70")),
            entry("CAD", new BigDecimal("0.16")),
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
            entry("NZD", new BigDecimal("0.20")),
            entry("PKR", new BigDecimal("33")),
            entry("RUB", new BigDecimal("12")),
            entry("SAR", new BigDecimal("0.45")),
            entry("SEK", new BigDecimal("1.27")),
            entry("SGD", new BigDecimal("0.16")),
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

    /**
     * Smallest sensible wallet recharge: enough to afford at least one
     * unlock in the user's own currency, rounded up to a whole unit (wallet
     * amounts are integers — see WalletService.initiateRecharge). A flat
     * ₹10-equivalent floor would force a USD/EUR/CNY user to recharge many
     * times more than they actually need, since those currencies are worth
     * far more than ₹10 per unit — most of them (and anything unlisted,
     * via foreignViewerAmount=1) already work out to a minimum of 1.
     * Domestic (INR) keeps the flat ₹10 floor matching the
     * domestic-domestic unlock price directly.
     */
    public BigDecimal getMinimumRechargeAmount(String currencyCode) {
        if (currencyCode == null || "INR".equalsIgnoreCase(currencyCode)) {
            return domesticToDomesticAmount;
        }
        BigDecimal unlockCost = getForeignAmountForCurrency(currencyCode);
        BigDecimal rounded = unlockCost.setScale(0, RoundingMode.CEILING);
        return rounded.max(BigDecimal.ONE);
    }
}
