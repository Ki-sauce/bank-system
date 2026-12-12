package com.bank.bankingservice.service;

import com.bank.bankingservice.dto.BalanceResponse;
import com.bank.bankingservice.model.WalletBalance;
import com.bank.bankingservice.repository.WalletBalanceRepository;
import com.bank.bankingservice.exception.WalletNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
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
                        .orElseThrow(()-> new WalletNotFoundException(walletId));

        return new BalanceResponse(
                walletId,
                wb.getBalance()
        );
    }
}