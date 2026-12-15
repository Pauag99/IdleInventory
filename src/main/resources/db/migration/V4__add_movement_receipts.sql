CREATE TABLE movement_receipts (
    adventurer_id UUID NOT NULL REFERENCES adventurers(id) ON DELETE CASCADE,
    idempotency_key UUID NOT NULL,
    operation TEXT NOT NULL CHECK (operation IN ('ENTRY', 'CONSUMPTION')),
    material_code TEXT COLLATE "C" NOT NULL,
    amount INTEGER NOT NULL CHECK (amount > 0),
    result_quantity INTEGER CHECK (result_quantity >= 0),
    PRIMARY KEY (adventurer_id, idempotency_key)
);
-- A null result is only an uncommitted claim. The transaction fills it before commit.
