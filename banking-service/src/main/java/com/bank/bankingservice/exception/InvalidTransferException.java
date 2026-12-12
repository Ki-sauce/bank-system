package com.bank.bankingservice.exception;

public class InvalidTransferException
        extends RuntimeException {

    public InvalidTransferException(String message) {
        super(
            "Invalid transfer: " + message
        );
    }
}
