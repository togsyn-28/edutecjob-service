package com.togsyn.tech.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ViewCostResponseDTO {

    private BigDecimal amount;
    private boolean alreadyUnlocked;
    private String currencyCode;
    private String currencySymbol;

}