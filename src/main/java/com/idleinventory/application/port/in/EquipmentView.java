package com.idleinventory.application.port.in;

import java.util.UUID;

import com.idleinventory.domain.EquipmentType;

public record EquipmentView(UUID adventurerId, UUID equipmentId, String equipmentCode, boolean locked,
                            EquipmentType type) {
    public EquipmentView(UUID adventurerId, UUID equipmentId, String equipmentCode, boolean locked) {
        this(adventurerId, equipmentId, equipmentCode, locked, EquipmentType.Gear.UNCLASSIFIED);
    }
}
