CREATE TABLE equipment_items (
    adventurer_id UUID NOT NULL REFERENCES adventurers(id) ON DELETE CASCADE,
    equipment_id UUID NOT NULL,
    equipment_code TEXT COLLATE "C" NOT NULL,
    locked BOOLEAN NOT NULL,
    PRIMARY KEY (adventurer_id, equipment_id),
    CONSTRAINT equipment_items_code_not_blank CHECK (
        length(translate(equipment_code,
            U&'\0009\000A\000B\000C\000D\001C\001D\001E\001F\0020\1680\2000\2001\2002\2003\2004\2005\2006\2008\2009\200A\2028\2029\205F\3000',
            '')) > 0
    )
);
