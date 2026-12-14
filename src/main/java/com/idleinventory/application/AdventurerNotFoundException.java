package com.idleinventory.application;

import java.util.UUID;

public final class AdventurerNotFoundException extends RuntimeException {
    public AdventurerNotFoundException(UUID id) {
        super("Adventurer not found: " + id);
    }
}
