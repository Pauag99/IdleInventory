package com.idleinventory.adapter.out.memory;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;

public final class InMemoryAdventurerRepository implements AdventurerRepository {

    private final ConcurrentMap<UUID, Adventurer> adventurers = new ConcurrentHashMap<>();

    @Override
    public void register(Adventurer adventurer) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
        if (adventurers.putIfAbsent(adventurer.id(), adventurer.copy()) != null) {
            throw new AdventurerAlreadyExistsException(adventurer.id());
        }
    }

    @Override
    public Optional<Adventurer> findById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        return Optional.ofNullable(adventurers.get(id)).map(Adventurer::copy);
    }

    @Override
    public void update(Adventurer adventurer) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
        if (adventurers.replace(adventurer.id(), adventurer.copy()) == null) {
            throw new AdventurerNotFoundException(adventurer.id());
        }
    }
}
