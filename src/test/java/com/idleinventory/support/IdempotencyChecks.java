package com.idleinventory.support;

import java.util.UUID;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.IdempotencyConflictException;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.application.port.out.MaterialMovement;
import com.idleinventory.domain.Adventurer;
import static org.assertj.core.api.Assertions.*;

public final class IdempotencyChecks {
    private IdempotencyChecks() {}

    public static void replayAndConflicts(AdventurerRepository repository, UUID id, UUID otherId) {
        repository.register(new Adventurer(id, "Ada"));
        repository.register(new Adventurer(otherId, "Lin"));
        var service = new MaterialService(repository);
        var key = UUID.randomUUID();
        var accepted = service.addMaterial(id, "ORE", 10, key);
        service.consumeMaterial(id, "ORE", 3, UUID.randomUUID());
        assertThat(service.addMaterial(id, "ORE", 10, key)).isEqualTo(accepted);
        assertThat(service.getMaterial(id, "ORE").quantity()).isEqualTo(7);
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(2);
        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 11, key)).isInstanceOf(IdempotencyConflictException.class);
        assertThatThrownBy(() -> service.addMaterial(id, "ore", 10, key)).isInstanceOf(IdempotencyConflictException.class);
        assertThatThrownBy(() -> service.addMaterial(id, " ORE ", 10, key)).isInstanceOf(IdempotencyConflictException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "ORE", 10, key)).isInstanceOf(IdempotencyConflictException.class);
        assertThat(service.addMaterial(otherId, "ORE", 10, key).quantity()).isEqualTo(10);
        var consumeKey = UUID.randomUUID();
        var consumed = service.consumeMaterial(id, "ORE", 7, consumeKey);
        assertThat(service.consumeMaterial(id, "ORE", 7, consumeKey)).isEqualTo(consumed);
        assertThat(service.getMaterial(id, "ORE").quantity()).isZero();
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(3);
    }

    public static void rejectionsDoNotReserveKey(AdventurerRepository repository, UUID id) {
        repository.register(new Adventurer(id, "Ada"));
        var service = new MaterialService(repository);
        var key = UUID.randomUUID();
        assertThatThrownBy(() -> service.consumeMaterial(id, "ORE", 5, key)).isInstanceOf(IllegalStateException.class);
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isZero();
        service.addMaterial(id, "ORE", 5, UUID.randomUUID());
        assertThat(service.consumeMaterial(id, "ORE", 5, key).quantity()).isZero();
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(2);
        var overflow = UUID.randomUUID();
        service.addMaterial(id, "ORE", Integer.MAX_VALUE, UUID.randomUUID());
        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 1, overflow)).isInstanceOf(ArithmeticException.class);
        service.consumeMaterial(id, "ORE", 1, UUID.randomUUID());
        assertThat(service.addMaterial(id, "ORE", 1, overflow).quantity()).isEqualTo(Integer.MAX_VALUE);
    }

    public static void simultaneousIdenticalKey(AdventurerRepository repository, UUID id) throws Exception {
        repository.register(new Adventurer(id, "Ada"));
        var gate = new CyclicBarrier(2);
        var applications = new AtomicInteger();
        var movement = new MaterialMovement(id, UUID.randomUUID(), MaterialMovement.Operation.ENTRY, "ORE", 5);
        try (var executor = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<MaterialView> send = () -> {
                gate.await(10, TimeUnit.SECONDS);
                return repository.executeMovement(movement, snapshot -> {
                    applications.incrementAndGet();
                    snapshot.adventurer().addMaterial("ORE", 5);
                    return new MaterialView(id, "ORE", snapshot.adventurer().materialQuantity("ORE"));
                });
            };
            var first = executor.submit(send);
            var second = executor.submit(send);
            assertThat(first.get(20, TimeUnit.SECONDS)).isEqualTo(second.get(20, TimeUnit.SECONDS));
        }
        assertThat(applications.get()).isEqualTo(1);
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(1);
        assertThat(repository.findById(id).orElseThrow().materialQuantity("ORE")).isEqualTo(5);
    }

    public static void simultaneousIncompatibleKey(AdventurerRepository repository, UUID id) throws Exception {
        repository.register(new Adventurer(id, "Ada"));
        var gate = new CyclicBarrier(2);
        var key = UUID.randomUUID();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> incompatible(repository, id, key, gate, 3));
            var second = executor.submit(() -> incompatible(repository, id, key, gate, 4));
            assertThat(List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(1);
        assertThat(repository.findById(id).orElseThrow().materialQuantity("ORE")).isIn(3, 4);
    }
    private static boolean incompatible(AdventurerRepository repository, UUID id, UUID key, CyclicBarrier gate, int amount) throws Exception {
        gate.await(10, TimeUnit.SECONDS);
        try { new MaterialService(repository).addMaterial(id, "ORE", amount, key); return true; }
        catch (IdempotencyConflictException expected) { return false; }
    }

    public static void differentKeysKeepOptimisticLocking(AdventurerRepository repository, UUID id) throws Exception {
        repository.register(new Adventurer(id, "Ada"));
        var gate = new CyclicBarrier(2);
        var keyA = UUID.randomUUID(); var keyB = UUID.randomUUID();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> different(repository, id, keyA, gate));
            var second = executor.submit(() -> different(repository, id, keyB, gate));
            var a = first.get(20, TimeUnit.SECONDS); var b = second.get(20, TimeUnit.SECONDS);
            assertThat(List.of(a, b)).containsExactlyInAnyOrder(true, false);
            assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(1);
            // The rejected key was rolled back and can be used after a fresh read.
            assertThat(new MaterialService(repository).addMaterial(id, "ORE", 1, a ? keyB : keyA).quantity()).isEqualTo(2);
        }
    }
    private static boolean different(AdventurerRepository repository, UUID id, UUID key, CyclicBarrier gate) {
        var movement = new MaterialMovement(id, key, MaterialMovement.Operation.ENTRY, "ORE", 1);
        try {
            repository.executeMovement(movement, snapshot -> {
                try { gate.await(10, TimeUnit.SECONDS); }
                catch (Exception exception) { throw new IllegalStateException(exception); }
                snapshot.adventurer().addMaterial("ORE", 1);
                return new MaterialView(id, "ORE", 1);
            });
            return true;
        } catch (AdventurerVersionConflictException expected) { return false; }
    }
}
