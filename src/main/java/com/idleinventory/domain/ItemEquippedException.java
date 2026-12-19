package com.idleinventory.domain;

import java.util.UUID;

public final class ItemEquippedException extends IllegalStateException {
    public ItemEquippedException(UUID id) {
        super("Equipment item is already equipped: " + id);
    }
}
