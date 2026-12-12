package com.bank.bankingservice.service;

import com.bank.bankingservice.dto.LedgerEntryResponse;
import com.bank.bankingservice.dto.TransactionHistoryResponse;
import com.bank.bankingservice.exception.WalletNotFoundException;
import com.bank.bankingservice.model.LedgerEntry;
import com.bank.bankingservice.repository.LedgerEntryRepository;
import com.bank.bankingservice.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class TransactionHistoryService {

    private static final int PAGE_SIZE = 20;

    private final LedgerEntryRepository repository;
    private final WalletRepository walletRepository;

    public TransactionHistoryService(
            LedgerEntryRepository repository,
            WalletRepository walletRepository
    ) {
        this.repository = repository;
        this.walletRepository = walletRepository;
    }

    public TransactionHistoryResponse getHistory(Long walletId, Long cursor) {
        if (!walletRepository.existsById(walletId)) {
            throw new WalletNotFoundException(walletId);
        }

        List<LedgerEntry> rows = (cursor == null)
                ? repository.findTop21ByWalletIdOrderByIdDesc(walletId)
                : repository.findTop21ByWalletIdAndIdLessThanOrderByIdDesc(walletId, cursor);

        boolean hasMore = rows.size() > PAGE_SIZE;
        List<LedgerEntry> page = hasMore ? rows.subList(0, PAGE_SIZE) : rows;
        Long nextCursor = hasMore ? page.get(page.size() - 1).getId() : null;

        List<LedgerEntryResponse> items = page.stream()
                .map(e -> new LedgerEntryResponse(
                        e.getId(),
                        e.getTransactionId(),
                        e.getWalletId(),
                        e.getEntryType(),
                        e.getAmount(),
                        e.getCreatedAt()
                ))
                .toList();

        return new TransactionHistoryResponse(items, nextCursor, hasMore);
    }
}