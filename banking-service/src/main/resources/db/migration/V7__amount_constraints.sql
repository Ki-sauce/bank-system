ALTER TABLE ledger_entries
ADD CONSTRAINT chk_positive_amount
CHECK (amount > 0);

ALTER TABLE wallet_balances
ADD CONSTRAINT chk_non_negative_balance
CHECK (balance >= 0);