package com.idleinventory.application.port.in;

import java.util.UUID;

public interface GetEquipmentInventoryUseCase {
    EquipmentInventoryView getEquipmentInventory(UUID adventurerId);
}
