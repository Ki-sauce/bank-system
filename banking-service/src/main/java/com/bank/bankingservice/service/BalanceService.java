package com.bank.bankingservice.service;

import com.bank.bankingservice.dto.BalanceResponse;
import com.bank.bankingservice.model.WalletBalance;
import com.bank.bankingservice.repository.WalletBalanceRepository;

import org.springframework.stereotype.Service;

@Service
public class BalanceService {

    private final WalletBalanceRepository repo;

    public BalanceService(
            WalletBalanceRepository repo
    ) {
        this.repo = repo;
    }

    public BalanceResponse getBalance(
            Long walletId
    ) {

        WalletBalance wb =
                repo.findById(walletId)
                        .orElseThrow();

        return new BalanceResponse(
                walletId,
                wb.getBalance()
        );
    }
}