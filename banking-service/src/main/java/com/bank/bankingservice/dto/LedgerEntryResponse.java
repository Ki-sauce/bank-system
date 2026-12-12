package com.bank.bankingservice.dto;

import com.bank.bankingservice.model.EntryType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        Long id,
        UUID transactionId,
        Long walletId,
        EntryType entryType,
        BigDecimal amount,
        Instant createdAt
) {}