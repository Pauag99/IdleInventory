package com.idleinventory.application;

import java.util.UUID;

public final class AdventurerVersionConflictException extends RuntimeException {
    public AdventurerVersionConflictException(UUID id) {
        super("Adventurer has been modified since it was read: " + id);
    }
}
