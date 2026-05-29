package com.bank.bankingservice.service;

import com.bank.bankingservice.model.Transaction;
import com.bank.bankingservice.model.Wallet;
import com.bank.bankingservice.repository.TransactionRepository;
import com.bank.bankingservice.repository.WalletRepository;

import jakarta.transaction.Transactional;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class WalletService {

    private final WalletRepository repo;
    private final TransactionRepository txRepo;

    public WalletService(
            WalletRepository repo,
            TransactionRepository txRepo
    ) {
        this.repo = repo;
        this.txRepo = txRepo;
    }

    public Wallet createWallet(Long userId) {

        Wallet wallet = new Wallet();

        wallet.setUserId(userId);
        wallet.setBalance(BigDecimal.ZERO);

        return repo.save(wallet);
    }

    public Wallet getWallet(Long userId) {

        return repo.findByUserId(userId)
                .orElseThrow(() ->
                        new RuntimeException("Wallet not found"));
    }

    @Transactional
    public void transfer(
            Long fromWalletId,
            Long toWalletId,
            BigDecimal amount
    ) {

        Wallet from = repo.findByIdForUpdate(fromWalletId)
                .orElseThrow(() ->
                        new RuntimeException("Sender wallet not found"));

        Wallet to = repo.findByIdForUpdate(toWalletId)
                .orElseThrow(() ->
                        new RuntimeException("Receiver wallet not found"));

        if (from.getBalance().compareTo(amount) < 0) {
            throw new RuntimeException("Insufficient balance");
        }

        from.setBalance(
                from.getBalance().subtract(amount)
        );

        to.setBalance(
                to.getBalance().add(amount)
        );

        repo.save(from);
        repo.save(to);

        Transaction tx = new Transaction();

        tx.setFromWalletId(fromWalletId);
        tx.setToWalletId(toWalletId);
        tx.setAmount(amount);

        txRepo.save(tx);
    }
}