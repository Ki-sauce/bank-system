INSERT INTO wallets (
    id,
    user_id,
    created_at
)
VALUES
(1, 1, NOW()),
(2, 2, NOW());

INSERT INTO wallet_balances (
    wallet_id,
    balance,
    updated_at
)
VALUES
(1, 10000.00, NOW()),
(2, 5000.00, NOW());