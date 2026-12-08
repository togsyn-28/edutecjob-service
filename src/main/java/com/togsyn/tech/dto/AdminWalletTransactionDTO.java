package com.togsyn.tech.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One wallet transaction (recharge or deduction) joined with the wallet owner,
 * for the admin dashboard's Wallet Balance / Total Revenue drill-downs.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminWalletTransactionDTO {

    private Long txnId;

    private String userId;

    private String firstName;

    private String lastName;

    private String email;

    /** RECHARGE, CONTACT_UNLOCK (profile view / contact unlock), DEBIT, REFUND */
    private String txnType;

    private BigDecimal amount;

    private String currencyCode;

    private LocalDateTime createdAt;
}
