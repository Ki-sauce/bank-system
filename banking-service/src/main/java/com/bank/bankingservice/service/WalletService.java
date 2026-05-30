package com.bank.bankingservice.service;

import com.bank.bankingservice.model.*;
import com.bank.bankingservice.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository balanceRepository;

    public WalletService(
            WalletRepository walletRepository,
            WalletBalanceRepository balanceRepository
    ) {
        this.walletRepository = walletRepository;
        this.balanceRepository = balanceRepository;
    }

    @Transactional
    public Wallet createWallet(Long userId) {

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