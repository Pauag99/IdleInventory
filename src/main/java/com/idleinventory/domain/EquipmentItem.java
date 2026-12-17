package com.idleinventory.domain;

import java.util.UUID;

public final class EquipmentItem {

    private final UUID id;
    private final String equipmentCode;
    private final EquipmentType type;
    private boolean locked;

    public EquipmentItem(UUID id, String equipmentCode) {
        this(id, equipmentCode, EquipmentType.Gear.UNCLASSIFIED);
    }

    public EquipmentItem(UUID id, String equipmentCode, EquipmentType type) {
        if (id == null) {
            throw new IllegalArgumentException("Equipment item id must not be null");
        }
        if (equipmentCode == null || equipmentCode.isBlank()) {
            throw new IllegalArgumentException("Equipment code must not be null or blank");
        }
        if (type == null) {
            throw new IllegalArgumentException("Equipment type must not be null");
        }
        this.type = type;
        this.id = id;
        this.equipmentCode = equipmentCode;
    }

    public UUID id() {
        return id;
    }

    public EquipmentItem copy() {
        var copy = new EquipmentItem(id, equipmentCode, type);
        copy.locked = locked;
        return copy;
    }

    public String equipmentCode() {
        return equipmentCode;
    }

    public EquipmentType type() {
        return type;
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
