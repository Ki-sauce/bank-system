package com.bank.bankingservice.service;

import com.bank.bankingservice.model.LedgerEntry;
import com.bank.bankingservice.repository.LedgerEntryRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TransactionHistoryService {

    private final LedgerEntryRepository repository;

    public TransactionHistoryService(
            LedgerEntryRepository repository
    ) {
        this.repository = repository;
    }

    public List<LedgerEntry>
    getHistory(
            Long walletId,
            Long cursor
    ) {

        if (cursor == null) {

            return repository
                    .findTop20ByWalletIdOrderByIdDesc(
                            walletId
                    );
        }

        return repository
                .findTop20ByWalletIdAndIdLessThanOrderByIdDesc(
                        walletId,
                        cursor
                );
    }
}