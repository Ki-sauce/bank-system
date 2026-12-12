package com.bank.bankingservice.exception;

public class DuplicateWalletException
        extends RuntimeException {

    public DuplicateWalletException(Long userId) {
        super(
            "Duplicate wallet: " + userId
        );
    }
}