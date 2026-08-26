package com.togsyn.tech.repo;

import com.togsyn.tech.entity.PaymentOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface PaymentOrderRepository extends JpaRepository<PaymentOrder, Long> {


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PaymentOrder> findByGatewayOrderId(String gatewayOrderId);




    @Modifying
    @Transactional
    @Query("UPDATE PaymentOrder p SET p.status = :newStatus, p.failureReason = :failureReason " +
            "WHERE p.id = :id AND p.status = :expectedStatus")
    int transitionStatus(@Param("id") Long id,
                         @Param("expectedStatus") String expectedStatus,
                         @Param("newStatus") String newStatus,
                         @Param("failureReason") String failureReason);

    @Modifying
    @Transactional
    @Query("UPDATE PaymentOrder p SET p.status = :newStatus, p.refundId = :refundId, " +
            "p.refundedAt = CURRENT_TIMESTAMP WHERE p.id = :id AND p.status = :expectedStatus")
    int transitionToRefunded(@Param("id") Long id,
                             @Param("expectedStatus") String expectedStatus,
                             @Param("newStatus") String newStatus,
                             @Param("refundId") String refundId);

    @Modifying
    @Transactional
    @Query("UPDATE PaymentOrder p SET p.status = :newStatus, p.refundReason = :reason " +
            "WHERE p.id = :id AND p.status = :expectedStatus")
    int transitionRefundFailed(@Param("id") Long id,
                               @Param("expectedStatus") String expectedStatus,
                               @Param("newStatus") String newStatus,
                               @Param("reason") String reason);
}