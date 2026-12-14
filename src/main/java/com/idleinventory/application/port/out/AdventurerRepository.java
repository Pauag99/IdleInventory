package com.idleinventory.application.port.out;

import java.util.Optional;
import java.util.UUID;

import com.idleinventory.domain.Adventurer;

public interface AdventurerRepository {

    /** Registers a new adventurer; rejects an existing id without replacing its data. */
    void register(Adventurer adventurer);

    /** Returns a detached copy; changes are persisted only through update. */
    Optional<Adventurer> findById(UUID id);

    /** Replaces an existing adventurer; rejects unknown ids without creating data. */
    void update(Adventurer adventurer);
}
