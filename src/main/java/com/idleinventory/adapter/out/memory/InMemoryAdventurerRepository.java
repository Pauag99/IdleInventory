package com.idleinventory.adapter.out.memory;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;

public final class InMemoryAdventurerRepository implements AdventurerRepository {

    private final ConcurrentMap<UUID, VersionedAdventurer> adventurers = new ConcurrentHashMap<>();

    @Override
    public void register(Adventurer adventurer) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
        if (adventurers.putIfAbsent(adventurer.id(), new VersionedAdventurer(adventurer.copy(), 0)) != null) {
            throw new AdventurerAlreadyExistsException(adventurer.id());
        }
    }

    @Override
    public Optional<VersionedAdventurer> findVersionedById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        return Optional.ofNullable(adventurers.get(id))
                .map(stored -> new VersionedAdventurer(stored.adventurer().copy(), stored.version()));
    }

    @Override
    public void update(Adventurer adventurer, long expectedVersion) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
        if (expectedVersion < 0) throw new IllegalArgumentException("Version must not be negative");
        adventurers.compute(adventurer.id(), (id, current) -> {
            if (current == null) throw new AdventurerNotFoundException(id);
            if (current.version() != expectedVersion) throw new AdventurerVersionConflictException(id);
            return new VersionedAdventurer(adventurer.copy(), Math.incrementExact(expectedVersion));
        });
    }
}
