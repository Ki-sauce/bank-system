package com.bank.bankingservice.controller;

import com.bank.bankingservice.model.LedgerEntry;
import com.bank.bankingservice.service.TransactionHistoryService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/transactions")
public class TransactionHistoryController {

    private final TransactionHistoryService service;

    public TransactionHistoryController(
            TransactionHistoryService service
    ) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<LedgerEntry>>
    getHistory(

            @RequestParam
            Long walletId,

            @RequestParam(required = false)
            Long cursor
    ) {

        return ResponseEntity.ok(
                service.getHistory(
                        walletId,
                        cursor
                )
        );
    }
}