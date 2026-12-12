package com.bank.bankingservice.controller;

import com.bank.bankingservice.dto.BalanceResponse;
import com.bank.bankingservice.dto.WalletResponse;
import com.bank.bankingservice.service.BalanceService;
import com.bank.bankingservice.service.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/wallets")
public class WalletController {

    private final WalletService walletService;
    private final BalanceService balanceService;

    public WalletController(
            WalletService walletService,
            BalanceService balanceService
    ) {
        this.walletService = walletService;
        this.balanceService = balanceService;
    }

    @PostMapping("/{userId}")
    public ResponseEntity<WalletResponse>
    createWallet(
            @PathVariable
            Long userId
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(walletService.createWallet(userId));
    }

    @GetMapping("/{walletId}")
    public ResponseEntity<BalanceResponse>
    getBalance(
            @PathVariable
            Long walletId
    ) {
        return ResponseEntity.ok(
                balanceService.getBalance(
                        walletId
                )
        );
    }
}