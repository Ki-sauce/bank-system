package com.bank.bankingservice.service;

import com.bank.bankingservice.dto.TransferRequest;
import com.bank.bankingservice.dto.TransferResponse;
import com.bank.bankingservice.exception.IdempotencyConflictException;
import com.bank.bankingservice.exception.InsufficientFundsException;
import com.bank.bankingservice.exception.InvalidTransferException;
import com.bank.bankingservice.exception.WalletNotFoundException;
import com.bank.bankingservice.model.*;
import com.bank.bankingservice.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferService {

    private final WalletBalanceRepository balanceRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerRepository;
    private final TransactionTemplate transactionTemplate;

    public TransferService(
            WalletBalanceRepository balanceRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerRepository,
            TransactionTemplate transactionTemplate
    ) {
        this.balanceRepository = balanceRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerRepository = ledgerRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public TransferResponse transfer(TransferRequest request, String idempotencyKey) {
        Long fromId = request.getFromWalletId();
        Long toId = request.getToWalletId();
        BigDecimal normalizedAmount = request.getAmount().setScale(2, RoundingMode.UNNECESSARY);

        if (fromId.equals(toId)) {
            throw new InvalidTransferException("Cannot transfer to the same wallet");
        }

        String requestHash = hashRequest(fromId, toId, normalizedAmount);

        // Fast-path idempotency check
        Optional<Transaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return verifyAndBuildReplay(existing.get(), requestHash, idempotencyKey);
        }

        try {
            return transactionTemplate.execute(status ->
                    executeTransfer(fromId, toId, normalizedAmount, idempotencyKey, requestHash)
            );
        } catch (DataIntegrityViolationException ex) {
            // Concurrent duplicate idempotency_key race: re-read in a fresh transaction
            Transaction winner = transactionRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> ex);
            return verifyAndBuildReplay(winner, requestHash, idempotencyKey);
        }
    }

    private TransferResponse executeTransfer(
            Long fromId,
            Long toId,
            BigDecimal amount,
            String idempotencyKey,
            String requestHash
    ) {
        Long firstLockId = Math.min(fromId, toId);
        Long secondLockId = Math.max(fromId, toId);

        WalletBalance first = balanceRepository.findByWalletIdForUpdate(firstLockId)
                .orElseThrow(() -> new WalletNotFoundException(firstLockId));
        WalletBalance second = balanceRepository.findByWalletIdForUpdate(secondLockId)
                .orElseThrow(() -> new WalletNotFoundException(secondLockId));

        WalletBalance sender = fromId.equals(firstLockId) ? first : second;
        WalletBalance receiver = fromId.equals(firstLockId) ? second : first;

        if (sender.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(fromId);
        }

        UUID transactionId = UUID.randomUUID();
        Instant now = Instant.now();

        Transaction tx = new Transaction();
        tx.setId(transactionId);
        tx.setTransactionType(TransactionType.TRANSFER);
        tx.setStatus(TransactionStatus.COMPLETED);
        tx.setIdempotencyKey(idempotencyKey);
        tx.setAmount(amount);
        tx.setRequestHash(requestHash);
        tx.setCreatedAt(now);
        // saveAndFlush forces unique constraint check immediately before mutating balances
        transactionRepository.saveAndFlush(tx);

        LedgerEntry debit = new LedgerEntry();
        debit.setTransactionId(transactionId);
        debit.setWalletId(fromId);
        debit.setEntryType(EntryType.DEBIT);
        debit.setAmount(amount);
        debit.setCreatedAt(now);
        ledgerRepository.save(debit);

        LedgerEntry credit = new LedgerEntry();
        credit.setTransactionId(transactionId);
        credit.setWalletId(toId);
        credit.setEntryType(EntryType.CREDIT);
        credit.setAmount(amount);
        credit.setCreatedAt(now);
        ledgerRepository.save(credit);

        sender.setBalance(sender.getBalance().subtract(amount));
        receiver.setBalance(receiver.getBalance().add(amount));
        sender.setUpdatedAt(now);
        receiver.setUpdatedAt(now);

        balanceRepository.save(sender);
        balanceRepository.save(receiver);

        return new TransferResponse(transactionId, tx.getStatus().name(), amount);
    }

    private TransferResponse verifyAndBuildReplay(Transaction existing, String requestHash, String idempotencyKey) {
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(idempotencyKey);
        }
        return new TransferResponse(existing.getId(), existing.getStatus().name(), existing.getAmount());
    }

    private String hashRequest(Long fromId, Long toId, BigDecimal amount) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String payload = fromId + ":" + toId + ":" + amount.toPlainString();
            return HexFormat.of().formatHex(digest.digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}