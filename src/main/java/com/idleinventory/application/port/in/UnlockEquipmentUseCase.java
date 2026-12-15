package com.idleinventory.application.port.in;

import java.util.UUID;

public interface UnlockEquipmentUseCase {
    EquipmentView unlockEquipment(UUID adventurerId, UUID equipmentId);
}
