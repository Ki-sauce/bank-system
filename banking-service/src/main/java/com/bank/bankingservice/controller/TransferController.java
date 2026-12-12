package com.bank.bankingservice.controller;

import com.bank.bankingservice.dto.TransferRequest;
import com.bank.bankingservice.dto.TransferResponse;
import com.bank.bankingservice.service.TransferService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/wallets")
@Validated
public class TransferController {

    private final TransferService transferService;

    public TransferController(
            TransferService transferService
    ) {
        this.transferService = transferService;
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransferResponse>
    transfer(
            @RequestHeader("Idempotency-Key")
            @NotBlank
            String idempotencyKey,

            @Valid
            @RequestBody
            TransferRequest request
    ) {
        return ResponseEntity.ok(
                transferService.transfer(
                        request,
                        idempotencyKey
                )
        );
    }
}