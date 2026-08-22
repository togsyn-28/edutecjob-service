package com.togsyn.tech.dto;

import java.math.BigDecimal;

public record WalletBalanceDTO(
        BigDecimal balance,
        String currencyCode,
        String currencySymbol
) {}
