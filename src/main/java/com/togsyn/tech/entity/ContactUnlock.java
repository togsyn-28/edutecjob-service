package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "contact_unlocks")
@Getter
@Setter
public class ContactUnlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "unlocked_by")
    private UserDetails unlockedBy;

    @ManyToOne
    @JoinColumn(name = "target_user")
    private UserDetails targetUser;

    private String targetType;

    private BigDecimal amountPaid;

    private LocalDateTime unlockedAt;

}