package com.idleinventory.application.port.out;

import com.idleinventory.application.IdempotencyConflictException;
import com.idleinventory.application.port.in.MaterialView;

public record MovementReceipt(MaterialMovement movement, MaterialView result) {
    public MaterialView replay(MaterialMovement requested) {
        if (!movement.equals(requested)) throw new IdempotencyConflictException();
        return result;
    }
}
