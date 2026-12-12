package com.bank.bankingservice.controller;

import com.bank.bankingservice.service.TransactionHistoryService;
import com.bank.bankingservice.dto.TransactionHistoryResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    public ResponseEntity<TransactionHistoryResponse>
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