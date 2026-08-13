// entity/PaymentOrder.java
package com.togsyn.tech.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "payment_orders", indexes = {
        @Index(name = "idx_payment_orders_gateway_order_id", columnList = "gatewayOrderId", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long walletId;

    @Column(nullable = false, unique = true)
    private String gatewayOrderId; // Razorpay order_id / Stripe session id

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount; // TRUSTED amount, set at order-creation time only

    @Column(nullable = false)
    private String currency;

    @Column(nullable = false)
    private String gateway; // RAZORPAY / STRIPE

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING"; // PENDING, COMPLETED, FAILED

    @Column(nullable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;
}
