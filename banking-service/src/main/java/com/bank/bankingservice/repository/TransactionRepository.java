package com.bank.bankingservice.repository;

import com.bank.bankingservice.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository
        extends JpaRepository<Transaction, UUID> {

    Optional<Transaction>
    findByIdempotencyKey(String key);
}