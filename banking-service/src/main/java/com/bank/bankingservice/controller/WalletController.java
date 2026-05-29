package com.bank.bankingservice.controller;

import com.bank.bankingservice.dto.TransferRequest;
import com.bank.bankingservice.model.Wallet;
import com.bank.bankingservice.service.WalletService;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/wallets")
public class WalletController {

    private final WalletService service;

    public WalletController(WalletService service) {
        this.service = service;
    }

    @PostMapping("/{userId}")
    public Wallet create(@PathVariable Long userId) {
        return service.createWallet(userId);
    }

    @GetMapping("/{userId}")
    public Wallet get(@PathVariable Long userId) {
        return service.getWallet(userId);
    }

    @PostMapping("/transfer")
    public String transfer(@RequestBody TransferRequest req) {

        service.transfer(
                req.getFromWalletId(),
                req.getToWalletId(),
                req.getAmount()
        );

        return "Transfer successful";
    }
}