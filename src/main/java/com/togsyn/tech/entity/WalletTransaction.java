package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "wallet_transactions")
@Getter
@Setter
@RequiredArgsConstructor
@AllArgsConstructor
@Builder
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long txnId;

    @Column(nullable = false)
    private Long walletId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String txnType;

    @Column(nullable = false)
    private String status;

    private String gatewayOrderId;

    @Column(unique = true)
    private String gatewayPaymentId;

    @Column(nullable = false)
    @Builder.Default
    @CreationTimestamp
    private LocalDateTime createdAt =LocalDateTime.now();;

    @Column(name = "currency_code", nullable = false)
    private String currencyCode;

}
