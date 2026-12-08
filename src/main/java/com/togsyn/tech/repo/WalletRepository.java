package com.togsyn.tech.repo;

import com.togsyn.tech.entity.Wallet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface WalletRepository extends JpaRepository<Wallet, Long> {

    Wallet findByUserDetails_Id(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.userDetails.id = :userId")
    Optional<Wallet> findByUserDetails_IdForUpdate(@Param("userId") Long userId);

    @Query("select coalesce(sum(w.balance), 0) from Wallet w")
    BigDecimal sumAllBalances();
}
