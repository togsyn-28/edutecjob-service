package com.togsyn.tech.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class WalletDTO {

    private Long walletId;
    private Integer balance;
    private LocalDateTime updatedAt;

    private String currencyCode;
    private String currencySymbol;

}
