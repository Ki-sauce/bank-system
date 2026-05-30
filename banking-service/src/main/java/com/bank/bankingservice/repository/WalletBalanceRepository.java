package com.bank.bankingservice.repository;

import com.bank.bankingservice.model.WalletBalance;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface WalletBalanceRepository
        extends JpaRepository<WalletBalance, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT wb
        FROM WalletBalance wb
        WHERE wb.walletId = :walletId
    """)
    Optional<WalletBalance>
    findByWalletIdForUpdate(
            @Param("walletId")
            Long walletId
    );
}