package com.idleinventory.application.port.out;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.domain.Adventurer;

public interface AdventurerRepository {

    /** Replays an accepted key or atomically saves the change, incremented version and receipt.
     * The change runs only for a new key and must mutate the provided detached snapshot.
     * Failures do not reserve the key. Different keys retain optimistic concurrency checks. */
    MaterialView executeMovement(MaterialMovement movement, Function<VersionedAdventurer, MaterialView> change);

    /** Registers a new adventurer; rejects an existing id without replacing its data. */
    void register(Adventurer adventurer);

    /** Returns a detached copy; changes are persisted only through update. */
    default Optional<Adventurer> findById(UUID id) {
        return findVersionedById(id).map(VersionedAdventurer::adventurer);
    }

    /** Returns identity, materials, equipment and version from the same snapshot, detached from storage. */
    Optional<VersionedAdventurer> findVersionedById(UUID id);

    /** Atomically replaces only the expected version and increments it; rejects missing or stale data without changes. */
    void update(Adventurer adventurer, long expectedVersion);
}
