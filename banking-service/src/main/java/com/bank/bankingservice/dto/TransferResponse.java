package com.bank.bankingservice.dto;

import java.math.BigDecimal;
import java.util.UUID;

public class TransferResponse {

    private UUID transactionId;
    private String status;
    private BigDecimal amount;

    public TransferResponse() {}

    public TransferResponse(
            UUID transactionId,
            String status,
            BigDecimal amount
    ) {
        this.transactionId = transactionId;
        this.status = status;
        this.amount = amount;
    }

    public UUID getTransactionId() {
        return transactionId;
    }

    public String getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }
}