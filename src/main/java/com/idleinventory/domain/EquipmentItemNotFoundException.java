package com.idleinventory.domain;

import java.util.UUID;

public final class EquipmentItemNotFoundException extends IllegalStateException {
    public EquipmentItemNotFoundException(UUID id) {
        super("Equipment item not found: " + id);
    }
}
