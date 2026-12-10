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

    // Joins through Wallet the same way findAllWithOwnerByStatus() does --
    // without this join, a handful of transactions whose wallet_id points
    // at a wallet that no longer exists (orphaned rows, untraceable to any
    // real user) got silently counted here but correctly excluded from the
    // drill-down panel above, making the Total Revenue KPI disagree with
    // what the panel showed when clicked. Same reasoning as the role-code
    // stats cards: the number and what you see after clicking it must
    // describe the same population.
    @Query("""
    SELECT COALESCE(SUM(t.amount), 0)
    FROM WalletTransaction t, Wallet w
    WHERE t.walletId = w.walletId
    AND t.status = :status
    AND t.txnType IN :types
""")
    BigDecimal sumAmountByStatusAndTypes(
            @Param("status") String status,
            @Param("types") Collection<String> types
    );
}
