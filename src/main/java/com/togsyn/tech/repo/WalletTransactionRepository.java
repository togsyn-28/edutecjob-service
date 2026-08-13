package com.togsyn.tech.repo;

import com.togsyn.tech.entity.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {
    List<WalletTransaction> findByWalletId(Long walletId);

    // repo/WalletTransactionRepository.java — add this method
    boolean existsByGatewayPaymentId(String gatewayPaymentId);
}
