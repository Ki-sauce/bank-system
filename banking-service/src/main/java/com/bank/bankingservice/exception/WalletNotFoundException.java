package com.bank.bankingservice.exception;

public class WalletNotFoundException
        extends RuntimeException {

    public WalletNotFoundException(Long walletId) {

        super(
            "Wallet not found: " + walletId
        );
    }
}