package com.bank.bankingservice.exception;

public class IdempotencyConflictException
        extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        super(
            "Idempotency conflict: " + idempotencyKey
        );
    }
}
