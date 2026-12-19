package com.idleinventory.application.port.in;

import java.util.UUID;

import com.idleinventory.domain.EquipmentSlot;

public interface UnequipItemUseCase {
    void unequipItem(UUID adventurerId, EquipmentSlot slot);
}
