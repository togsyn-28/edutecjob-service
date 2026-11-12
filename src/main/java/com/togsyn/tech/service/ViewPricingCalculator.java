package com.togsyn.tech.service;

import com.togsyn.tech.utility.ProfileViewPricingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Single source of truth for what a "view profile" / "unlock contact" /
 * "download resume" action costs, shared by ProfileViewService,
 * ContactUnlockService and WalletService so these premium actions can't
 * silently drift apart in pricing rules again. Resume download isn't priced
 * separately from contact unlock — CandidateMatchingService gates the resume
 * URL behind the same contactUnlocked flag, so one charge covers both.
 */
@Component
@RequiredArgsConstructor
public class ViewPricingCalculator {

    private final ProfileViewPricingProperties pricingProperties;
    private final ExchangeRateService exchangeRateService;

    // A currency worth more than this many times the domestic (₹10) rate per
    // unit is priced so 1 unit affords exactly this many unlocks, rather
    // than scaling proportionally with how much stronger it is.
    private static final BigDecimal STRONG_CURRENCY_MULTIPLIER = BigDecimal.valueOf(5);
    private static final BigDecimal STRONG_CURRENCY_UNLOCK_RATE = new BigDecimal("0.20"); // 1 / 5

    /**
     * @param viewerCountry      ISO country code of the acting user (e.g. "IND")
     * @param targetCountry      ISO country code of the profile being viewed/unlocked
     * @param viewerCurrencyCode the acting user's wallet currency (e.g. "USD"), only
     *                           consulted when the viewer is foreign
     */
    public BigDecimal calculateCost(String viewerCountry, String targetCountry, String viewerCurrencyCode) {
        String domesticCountryCode = pricingProperties.getDomesticCountryCode();
        boolean viewerIsDomestic = domesticCountryCode.equalsIgnoreCase(viewerCountry);
        if (!viewerIsDomestic) {
            return getForeignUnlockCost(viewerCurrencyCode);
        }
        boolean targetIsDomestic = domesticCountryCode.equalsIgnoreCase(targetCountry);
        return targetIsDomestic
                ? pricingProperties.getDomesticToDomesticAmount()
                : pricingProperties.getDomesticToForeignAmount();
    }

    /**
     * Cost per unlock for a foreign viewer holding the given wallet currency,
     * derived from a live INR exchange rate where one is cached:
     *  - currencies worth more than 5x the domestic (₹10) rate per unit are
     *    priced at a flat 0.20/unlock — 1 unit affords exactly 5 unlocks.
     *  - everything else is priced so 1 unlock costs the same real value as
     *    the ₹10 domestic rate (domesticRate / inrPerUnit).
     * Falls back to ProfileViewPricingProperties' static snapshot table if no
     * live rate is cached for that currency (feed unreachable, or a currency
     * the feed doesn't cover).
     */
    public BigDecimal getForeignUnlockCost(String currencyCode) {
        BigDecimal domesticRate = pricingProperties.getDomesticToDomesticAmount();
        return exchangeRateService.getInrValuePerUnit(currencyCode)
                .map(inrPerUnit -> {
                    BigDecimal strongThreshold = domesticRate.multiply(STRONG_CURRENCY_MULTIPLIER);
                    if (inrPerUnit.compareTo(strongThreshold) > 0) {
                        return STRONG_CURRENCY_UNLOCK_RATE;
                    }
                    return domesticRate.divide(inrPerUnit, 4, RoundingMode.CEILING);
                })
                .orElseGet(() -> pricingProperties.getForeignAmountForCurrency(currencyCode));
    }

    /**
     * Smallest sensible wallet recharge: enough to afford at least one
     * unlock in the user's own currency, rounded up to a whole unit (wallet
     * amounts are integers — see WalletService.initiateRecharge). A flat
     * ₹10-equivalent floor would force a USD/EUR/CNY user to recharge many
     * times more than they actually need, since those currencies are worth
     * far more than ₹10 per unit. Domestic (INR) keeps the flat ₹10 floor
     * matching the domestic-domestic unlock price directly.
     */
    public BigDecimal getMinimumRechargeAmount(String currencyCode) {
        if (currencyCode == null || "INR".equalsIgnoreCase(currencyCode)) {
            return pricingProperties.getDomesticToDomesticAmount();
        }
        BigDecimal unlockCost = getForeignUnlockCost(currencyCode);
        BigDecimal rounded = unlockCost.setScale(0, RoundingMode.CEILING);
        return rounded.max(BigDecimal.ONE);
    }

    /**
     * The domestic (INR) amount that a foreign currency's minimum recharge
     * is priced to be equivalent to — lets the frontend show e.g. "15,000
     * VND (~ Rs.10)" instead of a bare number that's meaningless without
     * context for very weak currencies.
     */
    public BigDecimal getDomesticEquivalentAmount() {
        return pricingProperties.getDomesticToDomesticAmount();
    }

    public String getDomesticCurrencyCode() {
        return "INR";
    }
}
