package com.idleinventory.adapter.out.postgres;

import java.util.UUID;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.domain.EquipmentItem;
import com.idleinventory.domain.EquipmentSlot;
import com.idleinventory.domain.EquipmentType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
@ActiveProfiles("postgres")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class JdbcAdventurerRepositoryTest {
    @Test void activeEquipmentSurvivesUpdates() {
        com.idleinventory.support.EquipmentRepositoryChecks.activeEquipment(repository, id);
    }

    @Test void rejectsIncompleteOrIncompatibleAssignmentsInsteadOfRepairingThem() {
        repository.register(new Adventurer(id, "Ada"));
        jdbc.update("INSERT INTO equipment_items VALUES (?, ?, 'axe', false, 'WEAPON', 'AXE', 'TWO_HANDED')", id, otherId);
        jdbc.update("INSERT INTO equipment_slots VALUES (?, 'MAIN_HAND', ?)", id, otherId);
        assertThatThrownBy(() -> repository.findById(id)).isInstanceOf(DataIntegrityViolationException.class);
        jdbc.update("UPDATE equipment_slots SET slot = 'HEAD' WHERE adventurer_id = ?", id);
        assertThatThrownBy(() -> repository.findById(id)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test void equipmentRoundTripAndIsolation() {
        com.idleinventory.support.EquipmentRepositoryChecks.roundTripAndIsolation(repository, id, otherId);
    }
    @Test void materialMovementsAndReplaysPreserveEquipment() {
        com.idleinventory.support.EquipmentRepositoryChecks.movementsAndReplaysPreserveEquipment(repository, id);
    }
    @Test void staleUpdatePreservesAcceptedEquipment() {
        com.idleinventory.support.EquipmentRepositoryChecks.staleUpdateCannotOverwriteEquipment(repository, id);
    }
    @Test void idempotencyReplaysOriginalResultAndRejectsConflictingData() {
        com.idleinventory.support.IdempotencyChecks.replayAndConflicts(repository, id, otherId);
    }
    @Test void rejectedMovementsDoNotReserveIdempotencyKey() {
        com.idleinventory.support.IdempotencyChecks.rejectionsDoNotReserveKey(repository, id);
    }
    @Test void simultaneousIdenticalKeysApplyOnce() throws Exception {
        com.idleinventory.support.IdempotencyChecks.simultaneousIdenticalKey(repository, id);
    }
    @Test void simultaneousIncompatibleKeysRejectOneRequest() throws Exception {
        com.idleinventory.support.IdempotencyChecks.simultaneousIncompatibleKey(repository, id);
    }
    @Test void differentKeysStillRejectStaleSnapshots() throws Exception {
        com.idleinventory.support.IdempotencyChecks.differentKeysKeepOptimisticLocking(repository, id);
    }

    @Test
    void coordinatedConcurrentUpdatesPreserveTheWinner() throws Exception {
        com.idleinventory.support.OptimisticLockingChecks.coordinatedUpdates(repository, id);
    }

    @Autowired private AdventurerRepository repository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private ApplicationContext context;
    private final UUID id = UUID.randomUUID();
    private final UUID otherId = UUID.randomUUID();

    @AfterEach
    void removeTestData() {
        for (var testId : new UUID[]{id, otherId}) {
            jdbc.update("DELETE FROM material_stocks WHERE adventurer_id = ?", testId);
            jdbc.update("DELETE FROM adventurers WHERE id = ?", testId);
        }
    }

    @Test
    void profileProvidesOnlyJdbcRepository() {
        assertThat(context.getBeansOfType(AdventurerRepository.class)).hasSize(1);
        assertThat(repository).isInstanceOf(JdbcAdventurerRepository.class);
    }

    @Test
    void registersAndLoadsCompleteIndependentAdventurer() {
        var original = stocked();
        repository.register(original);
        original.addMaterial("ORE", 10);

        var loaded = repository.findById(id).orElseThrow();
        assertThat(loaded).isNotSameAs(original);
        assertThat(loaded.id()).isEqualTo(id);
        assertThat(loaded.name()).isEqualTo("Ada");
        assertThat(loaded.materialInventory()).containsEntry("ORE", 5).containsEntry("WOOD", 7);
        loaded.consumeMaterial("ORE", 3);
        assertThat(repository.findById(id).orElseThrow().materialQuantity("ORE")).isEqualTo(5);
        repository.update(loaded, 0);
        loaded.addMaterial("ORE", 10);
        assertThat(repository.findById(id).orElseThrow().materialQuantity("ORE")).isEqualTo(2);
    }

    @Test
    void supportsEmptyInventoriesAndCompleteConsumption() {
        repository.register(new Adventurer(id, "Ada"));
        var loaded = repository.findById(id).orElseThrow();
        assertThat(loaded.materialInventory()).isEmpty();
        loaded.addMaterial("ORE", 5);
        repository.update(loaded, 0);
        loaded.consumeMaterial("ORE", 5);
        repository.update(loaded, 1);

        assertThat(repository.findById(id).orElseThrow().materialInventory()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM material_stocks WHERE adventurer_id = ?", Long.class, id)).isZero();
    }

    @Test
    void duplicatePreservesOriginalIdentityAndMaterials() {
        repository.register(stocked());
        assertThatThrownBy(() -> repository.register(new Adventurer(id, "Replacement")))
                .isInstanceOf(AdventurerAlreadyExistsException.class);

        var original = repository.findById(id).orElseThrow();
        assertThat(original.name()).isEqualTo("Ada");
        assertThat(original.materialQuantity("ORE")).isEqualTo(5);
    }

    @Test
    void missingAdventurerIsNotCreatedByUpdate() {
        assertThat(repository.findById(id)).isEmpty();
        assertThatThrownBy(() -> repository.update(stocked(), 0)).isInstanceOf(AdventurerNotFoundException.class);
        assertThat(repository.findById(id)).isEmpty();
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> repository.register(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.update(null, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.findById(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void preservesExactCodesSqlCharactersAndIsolationBetweenAdventurers() {
        var first = stocked();
        for (var code : new String[]{"ore", " ORE ", "x'; DROP TABLE adventurers; --"}) first.addMaterial(code, 1);
        repository.register(first);
        var other = new Adventurer(otherId, "Lin's adventurer");
        other.addMaterial("ORE", 9);
        repository.register(other);
        var changed = repository.findById(id).orElseThrow();
        changed.consumeMaterial("ORE", 3);
        repository.update(changed, 0);

        assertThat(repository.findById(id).orElseThrow().materialInventory()).isEqualTo(changed.materialInventory());
        assertThat(repository.findById(otherId).orElseThrow().materialQuantity("ORE")).isEqualTo(9);
        assertThat(repository.findById(otherId).orElseThrow().name()).isEqualTo("Lin's adventurer");
    }

    @Test
    void failedRegistrationRollsBackIdentityAndPreviouslyInsertedMaterials() {
        var adventurer = stocked();
        adventurer.addMaterial("ZZFAIL", 1);

        assertThatThrownBy(() -> failingRepository().register(adventurer))
                .isInstanceOf(DataIntegrityViolationException.class)
                .isNotInstanceOf(AdventurerAlreadyExistsException.class);

        assertThat(repository.findById(id)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM material_stocks WHERE adventurer_id = ?", Long.class, id)).isZero();
    }

    @Test
    void failedUpdateRestoresIdentityAndAllOriginalMaterials() {
        repository.register(stocked());
        var replacement = new Adventurer(id, "Changed name");
        replacement.addMaterial("A", 1);
        replacement.addMaterial("ZZFAIL", 1);

        assertThatThrownBy(() -> failingRepository().update(replacement, 0)).isInstanceOf(DataIntegrityViolationException.class);

        var original = repository.findById(id).orElseThrow();
        assertThat(original.name()).isEqualTo("Ada");
        assertThat(original.materialInventory()).isEqualTo(stocked().materialInventory());
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isZero();
    }

    private Adventurer stocked() {
        var adventurer = new Adventurer(id, "Ada");
        adventurer.addMaterial("ORE", 5);
        adventurer.addMaterial("WOOD", 7);
        return adventurer;
    }

    private JdbcAdventurerRepository failingRepository() {
        // Inject a write failure after real writes, without adding constraints to a shared database.
        var failingJdbc = new JdbcTemplate(dataSource) {
            @Override
            public int update(String sql, Object... args) {
                if (sql.startsWith("INSERT INTO material_stocks") && "ZZFAIL".equals(args[1])) {
                    throw new DataIntegrityViolationException("Injected material write failure");
                }
                return super.update(sql, args);
            }
        };
        return new JdbcAdventurerRepository(failingJdbc, transactionManager);
    }

    @Test
    void failureSavingReceiptRollsBackStockVersionAndClaim() {
        var originalState = com.idleinventory.support.EquipmentRepositoryChecks.stocked(id);
        repository.register(originalState);
        var key = UUID.randomUUID();
        var failingJdbc = new JdbcTemplate(dataSource) {
            @Override public int update(String sql, Object... args) {
                if (sql.startsWith("UPDATE movement_receipts SET result_quantity")) {
                    throw new DataIntegrityViolationException("Injected receipt failure after inventory writes");
                }
                return super.update(sql, args);
            }
        };
        var failing = new com.idleinventory.application.MaterialService(new JdbcAdventurerRepository(failingJdbc, transactionManager));
        assertThatThrownBy(() -> failing.addMaterial(id, "ORE", 3, key)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(repository.findById(id).orElseThrow().materialInventory()).isEqualTo(stocked().materialInventory());
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isZero();
        assertThat(com.idleinventory.support.EquipmentRepositoryChecks.pieces(repository.findById(id).orElseThrow()))
                .isEqualTo(com.idleinventory.support.EquipmentRepositoryChecks.pieces(originalState));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM movement_receipts WHERE adventurer_id = ?", Long.class, id)).isZero();
        assertThat(new com.idleinventory.application.MaterialService(repository).addMaterial(id, "ORE", 3, key).quantity()).isEqualTo(8);
    }

    @Test
    void materialWriteFailureAlsoRollsBackReceiptAndVersion() {
        repository.register(stocked());
        var key = UUID.randomUUID();
        var failing = new com.idleinventory.application.MaterialService(failingRepository());
        assertThatThrownBy(() -> failing.addMaterial(id, "ZZFAIL", 1, key)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(repository.findById(id).orElseThrow().materialInventory()).isEqualTo(stocked().materialInventory());
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM movement_receipts WHERE adventurer_id = ?", Long.class, id)).isZero();
        assertThat(new com.idleinventory.application.MaterialService(repository).addMaterial(id, "ZZFAIL", 1, key).quantity()).isEqualTo(1);
    }

    @Test void equipmentFailureRollsBackRegistrationCompletely() {
        var initial = com.idleinventory.support.EquipmentRepositoryChecks.stocked(id);
        initial.addEquipment(new com.idleinventory.domain.EquipmentItem(UUID.randomUUID(), "ZZFAIL"));
        assertThatThrownBy(() -> failingEquipmentRepository().register(initial)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(repository.findById(id)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM material_stocks WHERE adventurer_id = ?", Long.class, id)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM equipment_items WHERE adventurer_id = ?", Long.class, id)).isZero();
    }

    @Test void failureOnSecondHandRollsBackSlotsItemsMaterialsAndVersion() {
        var hero = new Adventurer(id, "Ada");
        hero.addEquipment(new EquipmentItem(otherId, "shield", EquipmentType.Gear.SHIELD));
        hero.equip(otherId, EquipmentSlot.OFF_HAND);
        repository.register(hero);

        var failingJdbc = new JdbcTemplate(dataSource) {
            @Override public int update(String sql, Object... args) {
                if (sql.startsWith("INSERT INTO equipment_slots") && "OFF_HAND".equals(args[1])) {
                    throw new DataIntegrityViolationException("Injected second hand failure");
                }
                return super.update(sql, args);
            }
        };
        var failing = new JdbcAdventurerRepository(failingJdbc, transactionManager);
        hero.addMaterial("ORE", 2);
        hero.addEquipment(new EquipmentItem(id, "axe",
                new EquipmentType.Weapon(EquipmentType.WeaponType.AXE, EquipmentType.Grip.TWO_HANDED)));
        hero.equip(id, EquipmentSlot.MAIN_HAND);
        assertThatThrownBy(() -> failing.update(hero, 0)).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessage("Injected second hand failure");

        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isZero();
        assertThat(saved.adventurer().materialInventory()).isEmpty();
        assertThat(saved.adventurer().equipmentInventory()).isEmpty();
        assertThat(saved.adventurer().equippedAt(EquipmentSlot.MAIN_HAND)).isEmpty();
        assertThat(saved.adventurer().equippedAt(EquipmentSlot.OFF_HAND).orElseThrow().id()).isEqualTo(otherId);
    }

    @Test void equipmentFailureRestoresIdentityMaterialsEquipmentAndVersion() {
        var original = com.idleinventory.support.EquipmentRepositoryChecks.stocked(id);
        repository.register(original);
        var changed = new Adventurer(id, "Changed name");
        changed.addMaterial("OTHER", 2);
        changed.addEquipment(new com.idleinventory.domain.EquipmentItem(UUID.fromString("00000000-0000-0000-0000-000000000001"), "A"));
        changed.addEquipment(new com.idleinventory.domain.EquipmentItem(UUID.fromString("00000000-0000-0000-0000-000000000002"), "ZZFAIL"));
        assertThatThrownBy(() -> failingEquipmentRepository().update(changed, 0)).isInstanceOf(DataIntegrityViolationException.class);
        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isZero();
        assertThat(saved.adventurer().name()).isEqualTo(original.name());
        assertThat(saved.adventurer().materialInventory()).isEqualTo(original.materialInventory());
        assertThat(com.idleinventory.support.EquipmentRepositoryChecks.pieces(saved.adventurer()))
                .isEqualTo(com.idleinventory.support.EquipmentRepositoryChecks.pieces(original));
    }

    @Test void equipmentFailureDuringMovementRollsBackStockVersionAndReceipt() {
        var original = com.idleinventory.support.EquipmentRepositoryChecks.stocked(id);
        original.addEquipment(new com.idleinventory.domain.EquipmentItem(UUID.randomUUID(), "ZZFAIL"));
        repository.register(original);
        var key = UUID.randomUUID();
        var service = new com.idleinventory.application.MaterialService(failingEquipmentRepository());
        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 3, key)).isInstanceOf(DataIntegrityViolationException.class);
        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isZero();
        assertThat(saved.adventurer().materialInventory()).isEqualTo(original.materialInventory());
        assertThat(com.idleinventory.support.EquipmentRepositoryChecks.pieces(saved.adventurer()))
                .isEqualTo(com.idleinventory.support.EquipmentRepositoryChecks.pieces(original));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM movement_receipts WHERE adventurer_id = ?", Long.class, id)).isZero();
        assertThat(new com.idleinventory.application.MaterialService(repository).addMaterial(id, "ORE", 3, key).quantity()).isEqualTo(8);
    }

    private JdbcAdventurerRepository failingEquipmentRepository() {
        var failingJdbc = new JdbcTemplate(dataSource) {
            @Override public int update(String sql, Object... args) {
                if (sql.startsWith("INSERT INTO equipment_items") && "ZZFAIL".equals(args[2])) {
                    throw new DataIntegrityViolationException("Injected equipment write failure");
                }
                return super.update(sql, args);
            }
        };
        return new JdbcAdventurerRepository(failingJdbc, transactionManager);
    }
}
