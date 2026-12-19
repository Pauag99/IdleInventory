package com.idleinventory.application.port.in;

import java.util.UUID;

public interface GetActiveEquipmentUseCase {
    ActiveEquipmentView getActiveEquipment(UUID adventurerId);
}
