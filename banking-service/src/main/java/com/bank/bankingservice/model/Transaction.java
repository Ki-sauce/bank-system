package com.bank.bankingservice.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fromWalletId;
    private Long toWalletId;

    private BigDecimal amount;

    private LocalDateTime timestamp = LocalDateTime.now();

    public void setFromWalletId(Long fromWalletId) {
        this.fromWalletId = fromWalletId;
    }
    
    public void setToWalletId(Long toWalletId) {
        this.toWalletId = toWalletId;
    }
    
    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

}