package com.idleinventory.application.port.in;

import java.util.UUID;

public interface LockEquipmentUseCase {
    EquipmentView lockEquipment(UUID adventurerId, UUID equipmentId);
}
