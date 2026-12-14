CREATE TABLE adventurers (
    id UUID PRIMARY KEY,
    name TEXT NOT NULL,
    CONSTRAINT adventurers_name_not_blank CHECK (name ~ '[^[:space:]]')
);

CREATE TABLE material_stocks (
    adventurer_id UUID NOT NULL,
    material_code TEXT COLLATE "C" NOT NULL,
    quantity INTEGER NOT NULL,
    CONSTRAINT material_stocks_pk PRIMARY KEY (adventurer_id, material_code),
    CONSTRAINT material_stocks_adventurer_fk FOREIGN KEY (adventurer_id) REFERENCES adventurers (id),
    CONSTRAINT material_stocks_code_not_blank CHECK (material_code ~ '[^[:space:]]'),
    CONSTRAINT material_stocks_quantity_nonnegative CHECK (quantity >= 0)
);
