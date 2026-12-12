package com.bank.bankingservice.repository;

import com.bank.bankingservice.model.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository
        extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry>
    findTop21ByWalletIdOrderByIdDesc(
            Long walletId
    );

    List<LedgerEntry>
    findTop21ByWalletIdAndIdLessThanOrderByIdDesc(
            Long walletId,
            Long cursor
    );

    List<LedgerEntry>
    findByTransactionId(UUID transactionId);
}