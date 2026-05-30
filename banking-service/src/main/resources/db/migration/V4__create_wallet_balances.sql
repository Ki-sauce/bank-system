CREATE TABLE wallet_balances (
    wallet_id BIGINT PRIMARY KEY,

    balance NUMERIC(19,2) NOT NULL DEFAULT 0,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet_balance_wallet
        FOREIGN KEY (wallet_id)
        REFERENCES wallets(id)
);