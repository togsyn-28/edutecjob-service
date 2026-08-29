package com.togsyn.tech.utility;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@ConfigurationProperties(prefix = "profile-view.pricing")
@Data
public class ProfileViewPricingProperties {

    private String domesticCountryCode = "IND";
    private BigDecimal domesticToDomesticAmount = BigDecimal.TEN;
    private BigDecimal domesticToForeignAmount = BigDecimal.valueOf(20);
    private BigDecimal foreignViewerAmount = BigDecimal.ONE;
    private BigDecimal lowBalanceThreshold = BigDecimal.valueOf(50);
}
