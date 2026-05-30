package com.bank.bankingservice.service;

import com.bank.bankingservice.client.IdentityClient;
import com.bank.bankingservice.exception.UserNotFoundException;
import com.bank.bankingservice.model.Wallet;
import com.bank.bankingservice.model.WalletBalance;
import com.bank.bankingservice.repository.WalletBalanceRepository;
import com.bank.bankingservice.repository.WalletRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository balanceRepository;
    private final IdentityClient identityClient;

    public WalletService(
            WalletRepository walletRepository,
            WalletBalanceRepository balanceRepository,
            IdentityClient identityClient
    ) {
        this.walletRepository = walletRepository;
        this.balanceRepository = balanceRepository;
        this.identityClient = identityClient;
    }

    @Transactional
    public Wallet createWallet(Long userId) {

        if (!identityClient.userExists(userId)) {
            throw new UserNotFoundException(userId);
        }

        if (walletRepository.findByUserId(userId).isPresent()) {
            throw new IllegalStateException(
                    "Wallet already exists for user " + userId
            );
        }

        Wallet wallet = new Wallet();
        wallet.setUserId(userId);
        wallet.setCreatedAt(Instant.now());

        Wallet saved =
                walletRepository.save(wallet);

        WalletBalance balance =
                new WalletBalance();

        balance.setWalletId(saved.getId());
        balance.setBalance(BigDecimal.ZERO);
        balance.setUpdatedAt(Instant.now());

        balanceRepository.save(balance);

        return saved;
    }
}