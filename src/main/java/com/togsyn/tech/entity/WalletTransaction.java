package com.togsyn.tech.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "wallet_transactions")
public class    WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long txnId;

    @Column(nullable = false)
    private Long walletId;   // FK to wallet.wallet_id

    @Column(nullable = false)
    private Integer amount;

    @Column(nullable = false)
    private String txnType;   // RECHARGE / PAYMENT

    @Column(nullable = false)
    private String status;    // SUCCESS / FAILED

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // Constructors
    public WalletTransaction() {}
    public WalletTransaction(Long walletId, Integer amount, String txnType, String status) {
        this.walletId = walletId;
        this.amount = amount;
        this.txnType = txnType;
        this.status = status;
    }

    // Getters & Setters
    public Long getTxnId() { return txnId; }
    public void setTxnId(Long txnId) { this.txnId = txnId; }

    public Long getWalletId() { return walletId; }
    public void setWalletId(Long walletId) { this.walletId = walletId; }

    public Integer getAmount() { return amount; }
    public void setAmount(Integer amount) { this.amount = amount; }

    public String getTxnType() { return txnType; }
    public void setTxnType(String txnType) { this.txnType = txnType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
