package com.idleinventory.application.port.in;

import java.util.UUID;

public interface GetMaterialInventoryUseCase {
    MaterialInventoryView getInventory(UUID adventurerId);
}
