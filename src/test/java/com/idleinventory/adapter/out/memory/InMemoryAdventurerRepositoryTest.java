package com.idleinventory.adapter.out.memory;

import java.util.UUID;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.AdventurerService;
import com.idleinventory.application.port.in.AdventurerView;
import com.idleinventory.domain.Adventurer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryAdventurerRepositoryTest {
    @Test void activeEquipmentSurvivesUpdates() {
        com.idleinventory.support.EquipmentRepositoryChecks.activeEquipment(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }
    @Test void equipmentRoundTripAndIsolation() {
        com.idleinventory.support.EquipmentRepositoryChecks.roundTripAndIsolation(new InMemoryAdventurerRepository(), UUID.randomUUID(), UUID.randomUUID());
    }
    @Test void materialMovementsAndReplaysPreserveEquipment() {
        com.idleinventory.support.EquipmentRepositoryChecks.movementsAndReplaysPreserveEquipment(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }
    @Test void staleUpdatePreservesAcceptedEquipment() {
        com.idleinventory.support.EquipmentRepositoryChecks.staleUpdateCannotOverwriteEquipment(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }
    @Test void idempotencyReplaysOriginalResultAndRejectsConflictingData() {
        com.idleinventory.support.IdempotencyChecks.replayAndConflicts(new InMemoryAdventurerRepository(), UUID.randomUUID(), UUID.randomUUID());
    }
    @Test void rejectedMovementsDoNotReserveIdempotencyKey() {
        com.idleinventory.support.IdempotencyChecks.rejectionsDoNotReserveKey(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }
    @Test void simultaneousIdenticalKeysApplyOnce() throws Exception {
        com.idleinventory.support.IdempotencyChecks.simultaneousIdenticalKey(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }
    @Test void simultaneousIncompatibleKeysRejectOneRequest() throws Exception {
        com.idleinventory.support.IdempotencyChecks.simultaneousIncompatibleKey(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }
    @Test void differentKeysStillRejectStaleSnapshots() throws Exception {
        com.idleinventory.support.IdempotencyChecks.differentKeysKeepOptimisticLocking(new InMemoryAdventurerRepository(), UUID.randomUUID());
    }

    @Test
    void coordinatedConcurrentUpdatesPreserveTheWinner() throws Exception {
        com.idleinventory.support.OptimisticLockingChecks.coordinatedUpdates(
                new InMemoryAdventurerRepository(), UUID.randomUUID());
    }

    @Test
    void registersAndFindsAdventurersIndependently() {
        var repository = new InMemoryAdventurerRepository();
        var first = new Adventurer(UUID.randomUUID(), "Ada");
        var second = new Adventurer(UUID.randomUUID(), "Lin");
        repository.register(first);
        repository.register(second);

        assertThat(repository.findById(first.id()).orElseThrow().name()).isEqualTo("Ada");
        assertThat(repository.findById(second.id()).orElseThrow().name()).isEqualTo("Lin");
    }

    @Test
    void returnsEmptyForUnknownId() {
        assertThat(new InMemoryAdventurerRepository().findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void rejectsDuplicateWithoutReplacingOriginalOrItsStock() {
        var repository = new InMemoryAdventurerRepository();
        var id = UUID.randomUUID();
        var original = new Adventurer(id, "Ada");
        original.addMaterial("ORE", 5);
        repository.register(original);

        assertThatThrownBy(() -> repository.register(new Adventurer(id, "Replacement")))
                .isInstanceOf(AdventurerAlreadyExistsException.class);

        var stored = repository.findById(id).orElseThrow();
        assertThat(stored.name()).isEqualTo("Ada");
        assertThat(stored.materialQuantity("ORE")).isEqualTo(5);
    }

    @Test
    void repositoryInstancesDoNotShareData() {
        var first = new InMemoryAdventurerRepository();
        var second = new InMemoryAdventurerRepository();
        var adventurer = new Adventurer(UUID.randomUUID(), "Ada");
        first.register(adventurer);

        assertThat(second.findById(adventurer.id())).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        var repository = new InMemoryAdventurerRepository();

        assertThatThrownBy(() -> repository.register(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.findById(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.update(null, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void storesDetachedCopiesOnRegistrationAndUpdate() {
        var repository = new InMemoryAdventurerRepository();
        var original = new Adventurer(UUID.randomUUID(), "Ada");
        original.addMaterial("ORE", 5);
        repository.register(original);
        original.addMaterial("ORE", 1);
        assertThat(repository.findById(original.id()).orElseThrow().materialQuantity("ORE")).isEqualTo(5);

        var loaded = repository.findById(original.id()).orElseThrow();
        loaded.consumeMaterial("ORE", 3);
        assertThat(repository.findById(original.id()).orElseThrow().materialQuantity("ORE")).isEqualTo(5);
        repository.update(loaded, 0);
        loaded.addMaterial("ORE", 10);
        assertThat(repository.findById(original.id()).orElseThrow().materialQuantity("ORE")).isEqualTo(2);
    }

    @Test
    void updateRejectsMissingAdventurerWithoutRegisteringIt() {
        var repository = new InMemoryAdventurerRepository();
        var adventurer = new Adventurer(UUID.randomUUID(), "Ada");

        assertThatThrownBy(() -> repository.update(adventurer, 0)).isInstanceOf(AdventurerNotFoundException.class);
        assertThat(repository.findById(adventurer.id())).isEmpty();
    }

    @Test
    void useCasesWorkWithMemoryAdapterWithoutSpring() {
        var service = new AdventurerService(new InMemoryAdventurerRepository());
        var firstId = UUID.randomUUID();
        var secondId = UUID.randomUUID();

        service.create(firstId, "Ada");
        service.create(secondId, "Lin");

        assertThat(service.get(firstId)).isEqualTo(new AdventurerView(firstId, "Ada"));
        assertThat(service.get(secondId)).isEqualTo(new AdventurerView(secondId, "Lin"));
        assertThatThrownBy(() -> service.create(firstId, "Replacement"))
                .isInstanceOf(AdventurerAlreadyExistsException.class);
        assertThat(service.get(firstId).name()).isEqualTo("Ada");
        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOf(AdventurerNotFoundException.class);
    }

    @Test
    void rejectedCreationDoesNotReserveId() {
        var service = new AdventurerService(new InMemoryAdventurerRepository());
        var id = UUID.randomUUID();

        assertThatThrownBy(() -> service.create(id, " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.get(id)).isInstanceOf(AdventurerNotFoundException.class);

        service.create(id, "Ada");
        assertThat(service.get(id).name()).isEqualTo("Ada");
    }
}
