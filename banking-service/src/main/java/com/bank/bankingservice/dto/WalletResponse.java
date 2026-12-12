package com.bank.bankingservice.dto;

import java.time.Instant;

public record WalletResponse(Long id, Long userId, Instant createdAt) {}