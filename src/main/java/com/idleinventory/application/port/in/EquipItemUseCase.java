package com.idleinventory.application.port.in;

import java.util.UUID;

import com.idleinventory.domain.EquipmentSlot;

public interface EquipItemUseCase {
    void equipItem(UUID adventurerId, UUID equipmentId, EquipmentSlot slot);
}
