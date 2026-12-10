package com.togsyn.tech.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * One user's current (unspent) wallet balance -- distinct from a wallet
 * transaction: this reflects the live wallet.balance column, not a
 * historical recharge/deduction row. Backs the admin dashboard's Wallet
 * Balance drill-down, which must sum to exactly the Wallet Balance KPI.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminWalletBalanceDTO {

    private String userId;

    private String firstName;

    private String lastName;

    private String email;

    private BigDecimal balance;

    private String currencyCode;
}
