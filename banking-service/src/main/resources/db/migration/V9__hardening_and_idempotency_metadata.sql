-- 1. Resync BIGSERIAL sequence after explicit IDs inserted in V8
SELECT setval(
    'wallets_id_seq',
    COALESCE((SELECT MAX(id) FROM wallets), 1),
    true
);

-- 2. Drop unused index on mutable balance column to restore PostgreSQL HOT updates
DROP INDEX IF EXISTS idx_wallet_balances_balance;

-- 3. Allow DEPOSIT transaction type for initial/external funding
ALTER TABLE transactions
DROP CONSTRAINT chk_transaction_type;

ALTER TABLE transactions
ADD CONSTRAINT chk_transaction_type
CHECK (transaction_type IN ('TRANSFER', 'DEPOSIT'));

-- 4. Add idempotency verification metadata to transactions
ALTER TABLE transactions
ADD COLUMN amount NUMERIC(19,2),
ADD COLUMN request_hash VARCHAR(64);

-- 5. Backfill any pre-existing transactions from ledger_entries before enforcing NOT NULL
UPDATE transactions t
SET amount = COALESCE(
        (SELECT le.amount FROM ledger_entries le WHERE le.transaction_id = t.id LIMIT 1),
        0.01
    ),
    request_hash = COALESCE(t.request_hash, md5(t.id::text))
WHERE t.amount IS NULL OR t.request_hash IS NULL;

-- 6. Reconcile V8 seeded balances with double-entry ledger records
INSERT INTO transactions (id, transaction_type, status, idempotency_key, amount, request_hash, created_at)
SELECT '00000000-0000-0000-0000-000000000001'::uuid, 'DEPOSIT', 'COMPLETED', 'seed-funding-wallet-1', 10000.00,
       'seed-wallet-1', NOW()
WHERE EXISTS (SELECT 1 FROM wallets WHERE id = 1)
  AND NOT EXISTS (SELECT 1 FROM ledger_entries WHERE wallet_id = 1);

INSERT INTO ledger_entries (transaction_id, wallet_id, entry_type, amount, created_at)
SELECT '00000000-0000-0000-0000-000000000001'::uuid, 1, 'CREDIT', 10000.00, NOW()
WHERE EXISTS (SELECT 1 FROM transactions WHERE id = '00000000-0000-0000-0000-000000000001'::uuid)
  AND NOT EXISTS (SELECT 1 FROM ledger_entries WHERE transaction_id = '00000000-0000-0000-0000-000000000001'::uuid);

INSERT INTO transactions (id, transaction_type, status, idempotency_key, amount, request_hash, created_at)
SELECT '00000000-0000-0000-0000-000000000002'::uuid, 'DEPOSIT', 'COMPLETED', 'seed-funding-wallet-2', 5000.00,
       'seed-wallet-2', NOW()
WHERE EXISTS (SELECT 1 FROM wallets WHERE id = 2)
  AND NOT EXISTS (SELECT 1 FROM ledger_entries WHERE wallet_id = 2);

INSERT INTO ledger_entries (transaction_id, wallet_id, entry_type, amount, created_at)
SELECT '00000000-0000-0000-0000-000000000002'::uuid, 2, 'CREDIT', 5000.00, NOW()
WHERE EXISTS (SELECT 1 FROM transactions WHERE id = '00000000-0000-0000-0000-000000000002'::uuid)
  AND NOT EXISTS (SELECT 1 FROM ledger_entries WHERE transaction_id = '00000000-0000-0000-0000-000000000002'::uuid);

-- 7. Enforce NOT NULL and positive amount on transactions
ALTER TABLE transactions
ALTER COLUMN amount SET NOT NULL,
ALTER COLUMN request_hash SET NOT NULL,
ADD CONSTRAINT chk_transaction_positive_amount CHECK (amount > 0);