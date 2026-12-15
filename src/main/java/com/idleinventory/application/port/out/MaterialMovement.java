package com.idleinventory.application.port.out;

import java.util.UUID;

public record MaterialMovement(UUID adventurerId, UUID key, Operation operation, String materialCode, int amount) {
    public enum Operation { ENTRY, CONSUMPTION }
    public MaterialMovement {
        if (adventurerId == null || key == null || operation == null || materialCode == null
                || materialCode.isBlank() || amount <= 0) {
            throw new IllegalArgumentException("Movement data and idempotency key must be valid");
        }
    }
}
