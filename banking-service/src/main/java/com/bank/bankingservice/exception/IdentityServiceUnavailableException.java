package com.bank.bankingservice.exception;

public class IdentityServiceUnavailableException
        extends RuntimeException {

    public IdentityServiceUnavailableException() {
        super("Identity service unavailable");
    }
}