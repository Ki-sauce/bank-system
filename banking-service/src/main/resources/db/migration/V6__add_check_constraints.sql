ALTER TABLE ledger_entries
ADD CONSTRAINT chk_entry_type
CHECK (
    entry_type IN ('DEBIT', 'CREDIT')
);

ALTER TABLE transactions
ADD CONSTRAINT chk_transaction_status
CHECK (
    status IN (
        'PENDING',
        'COMPLETED',
        'FAILED'
    )
);

ALTER TABLE transactions
ADD CONSTRAINT chk_transaction_type
CHECK (
    transaction_type IN (
        'TRANSFER'
    )
);