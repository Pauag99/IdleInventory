package com.idleinventory.application.port.in;

import java.util.UUID;

import com.idleinventory.domain.EquipmentType;

public interface AddEquipmentUseCase {
    default EquipmentView addEquipment(UUID adventurerId, UUID equipmentId, String equipmentCode) {
        return addEquipment(adventurerId, equipmentId, equipmentCode, EquipmentType.Gear.UNCLASSIFIED);
    }

    EquipmentView addEquipment(UUID adventurerId, UUID equipmentId, String equipmentCode, EquipmentType type);
}
