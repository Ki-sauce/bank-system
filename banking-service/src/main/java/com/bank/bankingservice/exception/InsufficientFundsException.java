package com.bank.bankingservice.exception;

public class InsufficientFundsException
        extends RuntimeException {

    public InsufficientFundsException(Long walletId) {

        super(
            "Insufficient funds: " + walletId
        );
    }
}