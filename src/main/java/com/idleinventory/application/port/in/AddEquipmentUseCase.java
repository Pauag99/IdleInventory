package com.idleinventory.application.port.in;

import java.util.UUID;

public interface AddEquipmentUseCase {
    EquipmentView addEquipment(UUID adventurerId, UUID equipmentId, String equipmentCode);
}
