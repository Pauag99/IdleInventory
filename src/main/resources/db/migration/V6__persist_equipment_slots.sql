ALTER TABLE equipment_items
    ADD COLUMN item_type TEXT NOT NULL DEFAULT 'UNCLASSIFIED',
    ADD COLUMN weapon_type TEXT,
    ADD COLUMN grip TEXT,
    ADD CONSTRAINT equipment_classification CHECK (
        (item_type IN ('UNCLASSIFIED', 'HELMET', 'CHEST_ARMOR', 'BOOTS', 'RING', 'COLLAR', 'SHIELD')
            AND weapon_type IS NULL AND grip IS NULL)
        OR (item_type = 'WEAPON' AND weapon_type IS NOT NULL AND grip IS NOT NULL
            AND weapon_type IN ('SWORD', 'AXE', 'BOW', 'DAGGER', 'STAFF', 'SPEAR', 'HAMMER')
            AND grip IN ('ONE_HANDED', 'TWO_HANDED'))
    );

CREATE TABLE equipment_slots (
    adventurer_id UUID NOT NULL,
    slot TEXT NOT NULL CHECK (slot IN ('MAIN_HAND', 'OFF_HAND', 'HEAD', 'CHEST',
                                       'FEET', 'RING_LEFT', 'RING_RIGHT', 'NECKLACE')),
    equipment_id UUID NOT NULL,
    PRIMARY KEY (adventurer_id, slot),
    FOREIGN KEY (adventurer_id, equipment_id)
        REFERENCES equipment_items(adventurer_id, equipment_id) ON DELETE CASCADE
);
