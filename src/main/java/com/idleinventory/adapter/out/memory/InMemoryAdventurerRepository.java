package com.idleinventory.adapter.out.memory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.application.port.out.MaterialMovement;
import com.idleinventory.application.port.out.MovementReceipt;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.domain.Adventurer;

public final class InMemoryAdventurerRepository implements AdventurerRepository {

    private record Stored(VersionedAdventurer snapshot, Map<UUID, MovementReceipt> receipts) {}
    private record Key(UUID adventurerId, UUID key) {}
    private final ConcurrentMap<UUID, Stored> adventurers = new ConcurrentHashMap<>();
    private final ConcurrentMap<Key, CompletableFuture<Void>> inFlight = new ConcurrentHashMap<>();

    @Override
    public MaterialView executeMovement(MaterialMovement movement, Function<VersionedAdventurer, MaterialView> change) {
        var key = new Key(movement.adventurerId(), movement.key());
        var completion = new CompletableFuture<Void>();
        for (;;) {
            var pending = inFlight.putIfAbsent(key, completion);
            if (pending == null) break;
            pending.join();
        }
        try {
            var current = adventurers.get(movement.adventurerId());
            if (current == null) throw new AdventurerNotFoundException(movement.adventurerId());
            var receipt = current.receipts().get(movement.key());
            if (receipt != null) return receipt.replay(movement);
            var snapshot = new VersionedAdventurer(current.snapshot().adventurer().copy(), current.snapshot().version());
            var result = change.apply(snapshot);
            adventurers.compute(movement.adventurerId(), (id, latest) -> {
                if (latest.snapshot().version() != snapshot.version()) throw new AdventurerVersionConflictException(id);
                var receipts = new HashMap<>(latest.receipts());
                receipts.put(movement.key(), new MovementReceipt(movement, result));
                return new Stored(new VersionedAdventurer(snapshot.adventurer().copy(), Math.incrementExact(snapshot.version())),
                        Map.copyOf(receipts));
            });
            return result;
        } finally {
            inFlight.remove(key, completion);
            completion.complete(null);
        }
    }

    @Override
    public void register(Adventurer adventurer) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
        if (adventurers.putIfAbsent(adventurer.id(), new Stored(new VersionedAdventurer(adventurer.copy(), 0), Map.of())) != null) {
            throw new AdventurerAlreadyExistsException(adventurer.id());
        }
    }

    @Override
    public Optional<VersionedAdventurer> findVersionedById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        return Optional.ofNullable(adventurers.get(id))
                .map(stored -> new VersionedAdventurer(stored.snapshot().adventurer().copy(), stored.snapshot().version()));
    }

    @Override
    public void update(Adventurer adventurer, long expectedVersion) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
        if (expectedVersion < 0) throw new IllegalArgumentException("Version must not be negative");
        adventurers.compute(adventurer.id(), (id, current) -> {
            if (current == null) throw new AdventurerNotFoundException(id);
            if (current.snapshot().version() != expectedVersion) throw new AdventurerVersionConflictException(id);
            return new Stored(new VersionedAdventurer(adventurer.copy(), Math.incrementExact(expectedVersion)), current.receipts());
        });
    }
}
