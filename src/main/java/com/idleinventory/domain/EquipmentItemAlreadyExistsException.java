package com.idleinventory.domain;

import java.util.UUID;

public final class EquipmentItemAlreadyExistsException extends IllegalStateException {
    public EquipmentItemAlreadyExistsException(UUID id) {
        super("Equipment item already exists: " + id);
    }
}
