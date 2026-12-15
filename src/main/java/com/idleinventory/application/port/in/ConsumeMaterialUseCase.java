package com.idleinventory.application.port.in;

import java.util.UUID;

public interface ConsumeMaterialUseCase {
    MaterialView consumeMaterial(UUID adventurerId, String materialCode, int amount, UUID idempotencyKey);
}
