package com.idleinventory.application.port.out;

import java.util.Objects;

import com.idleinventory.domain.Adventurer;

public record VersionedAdventurer(Adventurer adventurer, long version) {
    public VersionedAdventurer {
        Objects.requireNonNull(adventurer, "Adventurer must not be null");
        if (version < 0) throw new IllegalArgumentException("Version must not be negative");
    }
}
