package com.idleinventory.support;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public final class OptimisticLockingChecks {
    private OptimisticLockingChecks() {}

    public static void coordinatedUpdates(AdventurerRepository repository, UUID id) throws Exception {
        var original = new Adventurer(id, "Ada");
        original.addMaterial("ORE", 10);
        original.addMaterial("WOOD", 7);
        original.addEquipment(new com.idleinventory.domain.EquipmentItem(id, "SWORD"));
        original.lockEquipment(id);
        repository.register(original);
        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> update(repository, id, barrier, "A", 3));
            var second = executor.submit(() -> update(repository, id, barrier, "B", 4));
            var outcomes = List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(outcomes.stream().filter(Outcome::accepted).count()).isEqualTo(1);
            var winner = outcomes.stream().filter(Outcome::accepted).findFirst().orElseThrow();
            var saved = repository.findVersionedById(id).orElseThrow();
            assertThat(saved.version()).isEqualTo(1);
            assertThat(saved.adventurer().materialInventory()).isEqualTo(winner.adventurer().materialInventory());
            assertThat(EquipmentRepositoryChecks.pieces(saved.adventurer())).isEqualTo(EquipmentRepositoryChecks.pieces(winner.adventurer()));

            var stale = new Adventurer(id, "Stale replacement");
            stale.addMaterial("STALE", 99);
            assertThatThrownBy(() -> repository.update(stale, 0)).isInstanceOf(AdventurerVersionConflictException.class);
            var unchanged = repository.findVersionedById(id).orElseThrow();
            assertThat(unchanged.version()).isEqualTo(1);
            assertThat(unchanged.adventurer().name()).isEqualTo("Ada");
            assertThat(unchanged.adventurer().materialInventory()).isEqualTo(saved.adventurer().materialInventory());
            assertThat(EquipmentRepositoryChecks.pieces(unchanged.adventurer())).isEqualTo(EquipmentRepositoryChecks.pieces(saved.adventurer()));
            unchanged.adventurer().addMaterial("NEW", 1);
            repository.update(unchanged.adventurer(), unchanged.version());
            assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(2);
        }
    }

    private static Outcome update(AdventurerRepository repository, UUID id, CyclicBarrier barrier,
            String code, int amount) throws Exception {
        var loaded = repository.findVersionedById(id).orElseThrow();
        assertThat(loaded.version()).isZero();
        loaded.adventurer().consumeMaterial("ORE", amount);
        loaded.adventurer().addMaterial(code, 1);
        loaded.adventurer().addEquipment(new com.idleinventory.domain.EquipmentItem(
                UUID.nameUUIDFromBytes(code.getBytes(java.nio.charset.StandardCharsets.UTF_8)), code));
        barrier.await(10, TimeUnit.SECONDS);
        try {
            repository.update(loaded.adventurer(), loaded.version());
            return new Outcome(true, loaded.adventurer());
        } catch (AdventurerVersionConflictException expected) {
            return new Outcome(false, loaded.adventurer());
        }
    }

    private record Outcome(boolean accepted, Adventurer adventurer) {}
}
