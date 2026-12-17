package com.idleinventory.support;

import java.util.List;
import java.util.UUID;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.domain.EquipmentItem;
import com.idleinventory.domain.EquipmentSlot;
import com.idleinventory.domain.EquipmentType;
import static com.idleinventory.domain.EquipmentSlot.*;
import static com.idleinventory.domain.EquipmentType.Gear.*;
import static org.assertj.core.api.Assertions.*;

public final class EquipmentRepositoryChecks {
    public static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    public static final UUID SECOND = UUID.fromString("80000000-0000-0000-0000-000000000002");
    public static final UUID THIRD = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private EquipmentRepositoryChecks() {}

    public static void activeEquipment(AdventurerRepository repository, UUID id) {
        var hero = new Adventurer(id, "Ada");
        var sword = new EquipmentType.Weapon(EquipmentType.WeaponType.SWORD, EquipmentType.Grip.TWO_HANDED);
        hero.addEquipment(new EquipmentItem(FIRST, " Sword ", sword));
        hero.lockEquipment(FIRST);
        hero.equip(FIRST, MAIN_HAND);
        hero.addEquipment(new EquipmentItem(SECOND, "shield", SHIELD));
        var shortSword = new EquipmentType.Weapon(EquipmentType.WeaponType.SWORD, EquipmentType.Grip.ONE_HANDED);
        hero.addEquipment(new EquipmentItem(THIRD, "short", shortSword));
        var gear = java.util.Map.of(HEAD, HELMET, CHEST, CHEST_ARMOR, FEET, BOOTS,
                RING_LEFT, RING, RING_RIGHT, RING, NECKLACE, COLLAR);
        gear.forEach((slot, type) -> {
            var item = new EquipmentItem(UUID.randomUUID(), type.name(), type);
            hero.addEquipment(item);
            hero.equip(item.id(), slot);
        });
        repository.register(hero);
        var stale = repository.findVersionedById(id).orElseThrow();
        var loaded = stale.adventurer();
        assertThat(loaded.equipmentInventory()).containsOnlyKeys(SECOND, THIRD);
        for (var slot : EquipmentSlot.values()) {
            var expected = hero.equippedAt(slot).orElseThrow();
            var actual = loaded.equippedAt(slot).orElseThrow();
            assertThat(actual.id()).isEqualTo(expected.id());
            assertThat(actual.type()).isEqualTo(expected.type());
            assertThat(actual.equipmentCode()).isEqualTo(expected.equipmentCode());
            assertThat(actual.isLocked()).isEqualTo(expected.isLocked());
        }

        var service = new MaterialService(repository);
        var key = UUID.randomUUID();
        service.addMaterial(id, "ORE", 3, key);
        var current = repository.findVersionedById(id).orElseThrow();
        var changed = current.adventurer();
        assertThat(changed.equippedAt(OFF_HAND).orElseThrow().id()).isEqualTo(FIRST);
        changed.equip(SECOND, OFF_HAND);
        changed.equip(THIRD, MAIN_HAND);
        changed.unequip(RING_RIGHT);
        repository.update(changed, current.version());
        assertThatThrownBy(() -> repository.update(loaded, stale.version()))
                .isInstanceOf(AdventurerVersionConflictException.class);
        service.addMaterial(id, "ORE", 3, key);
        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isEqualTo(2);
        var result = saved.adventurer();
        assertThat(result.materialQuantity("ORE")).isEqualTo(3);
        assertThat(result.equippedAt(MAIN_HAND).orElseThrow().type()).isEqualTo(shortSword);
        assertThat(result.equippedAt(OFF_HAND).orElseThrow().id()).isEqualTo(SECOND);
        assertThat(result.equippedAt(RING_RIGHT)).isEmpty();
        assertThat(result.equipmentInventory()).containsOnlyKeys(FIRST, hero.equippedAt(RING_RIGHT).orElseThrow().id());
        assertThat(result.getEquipment(FIRST).isLocked()).isTrue();
        assertThat(result.getEquipment(FIRST).type()).isEqualTo(sword);
    }

    public record Piece(UUID id, String code, boolean locked) {}
    public static List<Piece> pieces(Adventurer adventurer) {
        return adventurer.equipmentInventory().values().stream()
                .map(item -> new Piece(item.id(), item.equipmentCode(), item.isLocked())).toList();
    }
    public static Adventurer stocked(UUID id) {
        var adventurer = new Adventurer(id, "Ada");
        adventurer.addMaterial("ORE", 5); adventurer.addMaterial("WOOD", 7);
        adventurer.addEquipment(new EquipmentItem(FIRST, " SWORD "));
        adventurer.addEquipment(new EquipmentItem(SECOND, " SWORD "));
        adventurer.lockEquipment(FIRST);
        return adventurer;
    }
    public static void roundTripAndIsolation(AdventurerRepository repository, UUID id, UUID otherId) {
        var original = stocked(id);
        var expected = original.copy();
        repository.register(original);
        assertThatThrownBy(() -> repository.register(new Adventurer(id, "Replacement")))
                .isInstanceOf(com.idleinventory.application.AdventurerAlreadyExistsException.class);
        original.unlockEquipment(FIRST); original.removeEquipment(FIRST); original.addMaterial("ORE", 99);
        var loaded = repository.findVersionedById(id).orElseThrow();
        assertThat(loaded.version()).isZero();
        assertThat(pieces(loaded.adventurer())).isEqualTo(pieces(expected));
        assertThat(loaded.adventurer().materialInventory()).isEqualTo(expected.materialInventory());
        loaded.adventurer().getEquipment(FIRST).unlock();
        assertThat(loaded.adventurer().getEquipment(FIRST).isLocked()).isTrue();
        loaded.adventurer().unlockEquipment(FIRST); loaded.adventurer().removeEquipment(FIRST);
        loaded.adventurer().addEquipment(new EquipmentItem(THIRD, "sword'; --"));
        assertThat(pieces(repository.findById(id).orElseThrow())).isEqualTo(pieces(expected));
        repository.update(loaded.adventurer(), loaded.version());
        var updated = repository.findVersionedById(id).orElseThrow();
        assertThat(updated.version()).isEqualTo(1);
        assertThat(pieces(updated.adventurer())).isEqualTo(pieces(loaded.adventurer()));
        assertThat(updated.adventurer().materialInventory()).isEqualTo(expected.materialInventory());
        loaded.adventurer().lockEquipment(THIRD);
        assertThat(repository.findById(id).orElseThrow().getEquipment(THIRD).isLocked()).isFalse();

        // Same piece UUID is scoped to its adventurer. Equipment-only loads also work.
        var other = new Adventurer(otherId, "Lin");
        other.addEquipment(new EquipmentItem(THIRD, "SHIELD"));
        repository.register(other);
        assertThat(repository.findById(otherId).orElseThrow().materialInventory()).isEmpty();
        assertThat(repository.findById(otherId).orElseThrow().getEquipment(THIRD).equipmentCode()).isEqualTo("SHIELD");
        updated.adventurer().removeEquipment(SECOND); updated.adventurer().removeEquipment(THIRD);
        repository.update(updated.adventurer(), updated.version());
        assertThat(repository.findById(id).orElseThrow().equipmentInventory()).isEmpty();
        assertThat(repository.findById(otherId).orElseThrow().equipmentInventory()).hasSize(1);
    }
    public static void movementsAndReplaysPreserveEquipment(AdventurerRepository repository, UUID id) {
        repository.register(stocked(id));
        var service = new MaterialService(repository);
        var key = UUID.randomUUID();
        var original = pieces(repository.findById(id).orElseThrow());
        assertThat(service.addMaterial(id, "ORE", 3, key).quantity()).isEqualTo(8);
        service.consumeMaterial(id, "ORE", 2, UUID.randomUUID());
        assertThat(pieces(repository.findById(id).orElseThrow())).isEqualTo(original);
        var loaded = repository.findVersionedById(id).orElseThrow();
        loaded.adventurer().unlockEquipment(FIRST); loaded.adventurer().removeEquipment(SECOND);
        loaded.adventurer().addEquipment(new EquipmentItem(THIRD, "SHIELD"));
        repository.update(loaded.adventurer(), loaded.version());
        var changed = pieces(loaded.adventurer());
        assertThat(service.addMaterial(id, "ORE", 3, key).quantity()).isEqualTo(8);
        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isEqualTo(3);
        assertThat(saved.adventurer().materialQuantity("ORE")).isEqualTo(6);
        assertThat(pieces(saved.adventurer())).isEqualTo(changed);
    }
    public static void staleUpdateCannotOverwriteEquipment(AdventurerRepository repository, UUID id) {
        repository.register(stocked(id));
        var stale = repository.findVersionedById(id).orElseThrow();
        var winner = repository.findVersionedById(id).orElseThrow();
        winner.adventurer().unlockEquipment(FIRST); winner.adventurer().removeEquipment(FIRST);
        winner.adventurer().lockEquipment(SECOND); winner.adventurer().addMaterial("ORE", 3);
        repository.update(winner.adventurer(), winner.version());
        stale.adventurer().addEquipment(new EquipmentItem(THIRD, "HELMET"));
        stale.adventurer().consumeMaterial("WOOD", 7);
        assertThatThrownBy(() -> repository.update(stale.adventurer(), stale.version()))
                .isInstanceOf(AdventurerVersionConflictException.class);
        var saved = repository.findVersionedById(id).orElseThrow();
        assertThat(saved.version()).isEqualTo(1);
        assertThat(pieces(saved.adventurer())).isEqualTo(pieces(winner.adventurer()));
        assertThat(saved.adventurer().materialInventory()).isEqualTo(winner.adventurer().materialInventory());
    }
}
