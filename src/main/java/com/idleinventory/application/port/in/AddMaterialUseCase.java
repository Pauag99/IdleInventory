package com.idleinventory.application.port.in;

import java.util.UUID;

public interface AddMaterialUseCase {
    MaterialView addMaterial(UUID adventurerId, String materialCode, int amount, UUID idempotencyKey);
}
