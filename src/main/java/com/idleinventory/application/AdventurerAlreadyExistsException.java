package com.idleinventory.application;

import java.util.UUID;

public final class AdventurerAlreadyExistsException extends RuntimeException {
    public AdventurerAlreadyExistsException(UUID id) {
        super("Adventurer already exists: " + id);
    }
}
