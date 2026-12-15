package com.idleinventory.domain;

import java.util.UUID;

public final class EquipmentItem {

    private final UUID id;
    private final String equipmentCode;
    private boolean locked;

    public EquipmentItem(UUID id, String equipmentCode) {
        if (id == null) {
            throw new IllegalArgumentException("Equipment item id must not be null");
        }
        if (equipmentCode == null || equipmentCode.isBlank()) {
            throw new IllegalArgumentException("Equipment code must not be null or blank");
        }
        this.id = id;
        this.equipmentCode = equipmentCode;
    }

    public UUID id() {
        return id;
    }

    public EquipmentItem copy() {
        var copy = new EquipmentItem(id, equipmentCode);
        copy.locked = locked;
        return copy;
    }

    public String equipmentCode() {
        return equipmentCode;
    }

    public boolean isLocked() {
        return locked;
    }

    public void lock() {
        locked = true;
    }

    public void unlock() {
        locked = false;
    }
}
