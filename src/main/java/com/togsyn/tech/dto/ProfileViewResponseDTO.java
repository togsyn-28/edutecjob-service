package com.togsyn.tech.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProfileViewResponseDTO {

    private UserDetailsDTO profile;
    private BigDecimal amountCharged;
    private BigDecimal remainingBalance;
    private boolean alreadyUnlocked;
    private String currencyCode;
    private String currencySymbol;

}
