package com.bank.bankingservice.service;

import com.bank.bankingservice.client.IdentityClient;
import com.bank.bankingservice.dto.WalletResponse;
import com.bank.bankingservice.exception.DuplicateWalletException;
import com.bank.bankingservice.exception.UserNotFoundException;
import com.bank.bankingservice.model.Wallet;
import com.bank.bankingservice.model.WalletBalance;
import com.bank.bankingservice.repository.WalletBalanceRepository;
import com.bank.bankingservice.repository.WalletRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository balanceRepository;
    private final IdentityClient identityClient;
    private final TransactionTemplate transactionTemplate;

    public WalletService(
            WalletRepository walletRepository,
            WalletBalanceRepository balanceRepository,
            IdentityClient identityClient,
            TransactionTemplate transactionTemplate
    ) {
        this.walletRepository = walletRepository;
        this.balanceRepository = balanceRepository;
        this.identityClient = identityClient;
        this.transactionTemplate = transactionTemplate;
    }

    public WalletResponse createWallet(Long userId) {
        // External HTTP call happens strictly OUTSIDE any DB transaction
        if (!identityClient.userExists(userId)) {
            throw new UserNotFoundException(userId);
        }

        try {
            return transactionTemplate.execute(status -> {
                Instant now = Instant.now();

                Wallet wallet = new Wallet();
                wallet.setUserId(userId);
                wallet.setCreatedAt(now);
                Wallet saved = walletRepository.saveAndFlush(wallet);

                WalletBalance balance = new WalletBalance();
                balance.setWalletId(saved.getId());
                balance.setBalance(BigDecimal.ZERO.setScale(2));
                balance.setUpdatedAt(now);
                balanceRepository.save(balance);

                return new WalletResponse(saved.getId(), saved.getUserId(), saved.getCreatedAt());
            });
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateWalletException(userId);
        }
    }
}