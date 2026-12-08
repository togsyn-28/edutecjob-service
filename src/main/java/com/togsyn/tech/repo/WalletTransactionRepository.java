package com.togsyn.tech.repo;

import com.togsyn.tech.dto.AdminWalletTransactionDTO;
import com.togsyn.tech.entity.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    List<WalletTransaction> findByWalletId(Long walletId);

    boolean existsByGatewayPaymentId(String gatewayPaymentId);

    // WalletTransaction only stores walletId (no JPA relation), so the owner is
    // resolved through Wallet -> UserDetails. Currency falls back to the wallet's
    // because older recharge rows (across both Stripe and Razorpay) were saved
    // without one.
    @Query("""
    SELECT new com.togsyn.tech.dto.AdminWalletTransactionDTO(
        t.txnId, u.userId, u.firstName, u.lastName, u.email,
        t.txnType, t.amount, COALESCE(t.currencyCode, w.currencyCode), t.createdAt)
    FROM WalletTransaction t, Wallet w
    JOIN w.userDetails u
    WHERE t.walletId = w.walletId
    AND t.status = :status
    ORDER BY t.createdAt DESC
""")
    List<AdminWalletTransactionDTO> findAllWithOwnerByStatus(@Param("status") String status);

    @Query("""
    SELECT COALESCE(SUM(t.amount), 0)
    FROM WalletTransaction t
    WHERE t.status = :status
    AND t.txnType IN :types
""")
    BigDecimal sumAmountByStatusAndTypes(
            @Param("status") String status,
            @Param("types") Collection<String> types
    );
}
