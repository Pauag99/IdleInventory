package com.idleinventory.application.port.in;

import java.util.UUID;

public interface GetEquipmentUseCase {
    EquipmentView getEquipment(UUID adventurerId, UUID equipmentId);
}
