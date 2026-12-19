package com.idleinventory.domain;

public final class IncompatibleSlotException extends IllegalArgumentException {
    public IncompatibleSlotException(EquipmentSlot slot) {
        super("Equipment item is incompatible with " + slot);
    }
}
