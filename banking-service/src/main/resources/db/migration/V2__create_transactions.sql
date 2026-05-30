CREATE TABLE transactions (
    id UUID PRIMARY KEY,

    transaction_type VARCHAR(50) NOT NULL,

    status VARCHAR(20) NOT NULL,

    idempotency_key VARCHAR(255) NOT NULL UNIQUE,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);