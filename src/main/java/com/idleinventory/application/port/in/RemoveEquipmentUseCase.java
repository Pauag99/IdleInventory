package com.idleinventory.application.port.in;

import java.util.UUID;

public interface RemoveEquipmentUseCase {
    void removeEquipment(UUID adventurerId, UUID equipmentId);
}
