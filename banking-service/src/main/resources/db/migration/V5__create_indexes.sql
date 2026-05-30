CREATE INDEX idx_ledger_wallet_id_id
ON ledger_entries(wallet_id, id DESC);

CREATE INDEX idx_ledger_transaction_id
ON ledger_entries(transaction_id);

CREATE INDEX idx_transactions_created_at
ON transactions(created_at DESC);

CREATE INDEX idx_transactions_status
ON transactions(status);

CREATE INDEX idx_wallet_balances_balance
ON wallet_balances(balance);