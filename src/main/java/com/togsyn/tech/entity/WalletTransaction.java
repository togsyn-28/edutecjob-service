package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.*;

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

    @Column(nullable = false)
    private Double amount;

    @Column(nullable = false)
    private String txnType;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    @Builder.Default
    @CreationTimestamp
    private LocalDateTime createdAt =LocalDateTime.now();;

}
