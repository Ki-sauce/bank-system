package com.bank.bankingservice.dto;

import java.util.List;

public record TransactionHistoryResponse(
        List<LedgerEntryResponse> items,
        Long nextCursor,
        boolean hasMore
) {}