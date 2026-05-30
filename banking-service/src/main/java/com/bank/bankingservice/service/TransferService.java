package com.bank.bankingservice.service;

import com.bank.bankingservice.dto.TransferRequest;
import com.bank.bankingservice.dto.TransferResponse;
import com.bank.bankingservice.model.*;
import com.bank.bankingservice.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class TransferService {

    private final WalletBalanceRepository balanceRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerRepository;

    public TransferService(
            WalletBalanceRepository balanceRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerRepository
    ) {
        this.balanceRepository = balanceRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerRepository = ledgerRepository;
    }

    @Transactional
    public TransferResponse transfer(
            TransferRequest request,
            String idempotencyKey
    ) {

        Transaction existing =
                transactionRepository
                        .findByIdempotencyKey(idempotencyKey)
                        .orElse(null);

        if (existing != null) {

            return new TransferResponse(
                    existing.getId(),
                    existing.getStatus().name(),
                    request.getAmount()
            );
        }

        Long fromId = request.getFromWalletId();
        Long toId = request.getToWalletId();

        if (fromId.equals(toId)) {
            throw new RuntimeException(
                    "Cannot transfer to same wallet"
            );
        }

        Long firstLockId =
                Math.min(fromId, toId);

        Long secondLockId =
                Math.max(fromId, toId);

        WalletBalance first =
                balanceRepository
                        .findByWalletIdForUpdate(firstLockId)
                        .orElseThrow();

        WalletBalance second =
                balanceRepository
                        .findByWalletIdForUpdate(secondLockId)
                        .orElseThrow();

        WalletBalance sender =
                fromId.equals(firstLockId)
                        ? first
                        : second;

        WalletBalance receiver =
                fromId.equals(firstLockId)
                        ? second
                        : first;

        if (sender.getBalance()
                .compareTo(request.getAmount()) < 0) {

            throw new RuntimeException(
                    "Insufficient funds"
            );
        }

        UUID transactionId =
                UUID.randomUUID();

        Instant now =
                Instant.now();

        Transaction tx =
                new Transaction();

        tx.setId(transactionId);
        tx.setTransactionType(
                TransactionType.TRANSFER
        );
        tx.setStatus(
                TransactionStatus.COMPLETED
        );
        tx.setIdempotencyKey(idempotencyKey);
        tx.setCreatedAt(now);

        transactionRepository.save(tx);

        LedgerEntry debit =
                new LedgerEntry();

        debit.setTransactionId(
                transactionId
        );
        debit.setWalletId(
                fromId
        );
        debit.setEntryType(
                EntryType.DEBIT
        );
        debit.setAmount(
                request.getAmount()
        );
        debit.setCreatedAt(now);

        ledgerRepository.save(debit);

        LedgerEntry credit =
                new LedgerEntry();

        credit.setTransactionId(
                transactionId
        );
        credit.setWalletId(
                toId
        );
        credit.setEntryType(
                EntryType.CREDIT
        );
        credit.setAmount(
                request.getAmount()
        );
        credit.setCreatedAt(now);

        ledgerRepository.save(credit);

        sender.setBalance(
                sender.getBalance()
                        .subtract(
                                request.getAmount()
                        )
        );

        receiver.setBalance(
                receiver.getBalance()
                        .add(
                                request.getAmount()
                        )
        );

        sender.setUpdatedAt(now);
        receiver.setUpdatedAt(now);

        balanceRepository.save(sender);
        balanceRepository.save(receiver);

        return new TransferResponse(
                transactionId,
                "COMPLETED",
                request.getAmount()
        );
    }
}