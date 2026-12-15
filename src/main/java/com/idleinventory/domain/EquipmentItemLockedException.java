package com.idleinventory.domain;

import java.util.UUID;

public final class EquipmentItemLockedException extends IllegalStateException {
    public EquipmentItemLockedException(UUID id) {
        super("Locked equipment item cannot be removed: " + id);
    }
}
