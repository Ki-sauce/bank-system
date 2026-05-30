CREATE TABLE ledger_entries (
    id BIGSERIAL PRIMARY KEY,

    transaction_id UUID NOT NULL,

    wallet_id BIGINT NOT NULL,

    entry_type VARCHAR(10) NOT NULL,

    amount NUMERIC(19,2) NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ledger_transaction
        FOREIGN KEY (transaction_id)
        REFERENCES transactions(id),

    CONSTRAINT fk_ledger_wallet
        FOREIGN KEY (wallet_id)
        REFERENCES wallets(id)
);