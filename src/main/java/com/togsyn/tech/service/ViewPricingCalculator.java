package com.togsyn.tech.service;

import com.togsyn.tech.utility.ProfileViewPricingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Single source of truth for what a "view profile" / "unlock contact" action
 * costs, shared by ProfileViewService and ContactUnlockService so the two
 * premium actions can't silently drift apart in pricing rules again.
 */
@Component
@RequiredArgsConstructor
public class ViewPricingCalculator {

    private final ProfileViewPricingProperties pricingProperties;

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
            return pricingProperties.getForeignAmountForCurrency(viewerCurrencyCode);
        }
        boolean targetIsDomestic = domesticCountryCode.equalsIgnoreCase(targetCountry);
        return targetIsDomestic
                ? pricingProperties.getDomesticToDomesticAmount()
                : pricingProperties.getDomesticToForeignAmount();
    }
}
