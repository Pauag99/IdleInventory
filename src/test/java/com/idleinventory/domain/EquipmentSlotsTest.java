package com.idleinventory.domain;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.idleinventory.domain.EquipmentType.Gear;
import com.idleinventory.domain.EquipmentType.Weapon;
import com.idleinventory.domain.EquipmentType.WeaponType;

import static com.idleinventory.domain.EquipmentSlot.*;
import static com.idleinventory.domain.EquipmentType.Grip.*;
import static org.assertj.core.api.Assertions.*;

class EquipmentSlotsTest {
    private final Adventurer hero = new Adventurer(UUID.randomUUID(), "Ada");
    private final Weapon sword = new Weapon(WeaponType.SWORD, ONE_HANDED);
    private final Weapon greatsword = new Weapon(WeaponType.SWORD, TWO_HANDED);

    private UUID add(String code, EquipmentType type) {
        var id = UUID.randomUUID();
        hero.addEquipment(new EquipmentItem(id, code, type));
        return id;
    }

    private void assertSlot(EquipmentSlot slot, UUID id) {
        assertThat(hero.equippedAt(slot)).map(EquipmentItem::id).contains(id);
    }

    @Test void allEightSlotsStartEmpty() {
        assertThat(EquipmentSlot.values()).hasSize(8);
        for (var slot : EquipmentSlot.values()) {
            assertThat(hero.equippedAt(slot)).isEmpty();
            hero.unequip(slot);
        }
        assertThat(hero.equipmentInventory()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(Gear.class)
    void onlyCompatibleSlotsAcceptGear(Gear gear) {
        Set<EquipmentSlot> compatible = switch (gear) {
            case HELMET -> Set.of(HEAD);
            case CHEST_ARMOR -> Set.of(CHEST);
            case BOOTS -> Set.of(FEET);
            case RING -> Set.of(RING_LEFT, RING_RIGHT);
            case COLLAR -> Set.of(NECKLACE);
            case SHIELD -> Set.of(OFF_HAND);
            case UNCLASSIFIED -> Set.of();
        };
        var id = add("custom", gear);
        for (var slot : EquipmentSlot.values()) {
            if (compatible.contains(slot)) {
                hero.equip(id, slot);
                assertSlot(slot, id);
                assertThat(hero.equipmentInventory()).isEmpty();
                hero.unequip(slot);
            } else {
                assertThatIllegalArgumentException().isThrownBy(() -> hero.equip(id, slot));
            }
            assertThat(hero.equipmentInventory()).containsOnlyKeys(id);
            assertThat(hero.equippedAt(slot)).isEmpty();
        }
    }

    @ParameterizedTest
    @EnumSource(WeaponType.class)
    void gripBelongsToTheWeaponModelNotTheFamily(WeaponType type) {
        var light = add("light", new Weapon(type, ONE_HANDED));
        var heavy = add("heavy", new Weapon(type, TWO_HANDED));
        hero.equip(light, OFF_HAND);
        assertThat(hero.equippedAt(MAIN_HAND)).isEmpty();
        hero.equip(heavy, MAIN_HAND);
        assertSlot(MAIN_HAND, heavy);
        assertSlot(OFF_HAND, heavy);
        assertThat(hero.equipmentInventory()).containsOnlyKeys(light);
        hero.equip(light, MAIN_HAND);
        assertSlot(MAIN_HAND, light);
        assertThat(hero.equippedAt(OFF_HAND)).isEmpty();
        assertThat(hero.equipmentInventory()).containsOnlyKeys(heavy);
    }

    @Test void swapsBothHandsWithoutLosingOrDuplicatingPieces() {
        var first = add("short", sword);
        var second = add("short", sword);
        var shield = add("shield", Gear.SHIELD);
        var heavy = add("large", greatsword);
        hero.equip(first, MAIN_HAND);
        hero.equip(second, OFF_HAND);
        assertSlot(MAIN_HAND, first);
        assertSlot(OFF_HAND, second);
        hero.equip(shield, OFF_HAND);
        assertSlot(MAIN_HAND, first);
        assertSlot(OFF_HAND, shield);
        hero.equip(heavy, MAIN_HAND);
        assertThat(hero.equipmentInventory()).containsOnlyKeys(first, second, shield);
        hero.equip(shield, OFF_HAND);
        assertThat(hero.equippedAt(MAIN_HAND)).isEmpty();
        assertSlot(OFF_HAND, shield);
        hero.equip(heavy, OFF_HAND);
        hero.unequip(OFF_HAND);
        assertThat(hero.equippedAt(MAIN_HAND)).isEmpty();
        assertThat(hero.equippedAt(OFF_HAND)).isEmpty();
        assertThat(hero.equipmentInventory()).containsOnlyKeys(first, second, shield, heavy);
    }

    @Test void ringsAreSelectedBySlotAndIdentifiedByUuid() {
        var left = add("ruby", Gear.RING);
        var right = add("ruby", Gear.RING);
        hero.equip(right, RING_RIGHT);
        assertThat(hero.equippedAt(RING_LEFT)).isEmpty();
        hero.equip(left, RING_LEFT);
        assertThatIllegalStateException().isThrownBy(() -> hero.equip(left, RING_RIGHT));
        assertSlot(RING_RIGHT, right);
        assertSlot(RING_LEFT, left);
        var replacement = add("ruby", Gear.RING);
        hero.equip(replacement, RING_LEFT);
        assertSlot(RING_RIGHT, right);
        assertSlot(RING_LEFT, replacement);
        assertThat(hero.equipmentInventory()).containsOnlyKeys(left);
    }

    @Test void rejectionPreservesBothHandsInventoryAndMaterials() {
        hero.addMaterial("ORE", 5);
        var heavy = add("large", greatsword);
        var legacy = UUID.randomUUID();
        hero.addEquipment(new EquipmentItem(legacy, "SWORD"));
        var helmet = add("helm", Gear.HELMET);
        hero.equip(heavy, MAIN_HAND);
        assertThatIllegalStateException().isThrownBy(() -> hero.removeEquipment(heavy));
        assertThatThrownBy(() -> hero.addEquipment(new EquipmentItem(heavy, "duplicate")))
                .isInstanceOf(EquipmentItemAlreadyExistsException.class);
        assertThatThrownBy(() -> hero.equip(UUID.randomUUID(), MAIN_HAND))
                .isInstanceOf(EquipmentItemNotFoundException.class);
        assertThatIllegalArgumentException().isThrownBy(() -> hero.equip(helmet, OFF_HAND));
        assertThatIllegalArgumentException().isThrownBy(() -> hero.equip(legacy, MAIN_HAND));
        assertThatIllegalArgumentException().isThrownBy(() -> hero.equip(helmet, null));
        assertSlot(MAIN_HAND, heavy);
        assertSlot(OFF_HAND, heavy);
        assertThat(hero.equipmentInventory()).containsOnlyKeys(legacy, helmet);
        assertThat(hero.materialQuantity("ORE")).isEqualTo(5);
    }

    @Test void copyAndQueriesDoNotShareMutablePiecesOrSlotAssignments() {
        var id = add(" Steel ", greatsword);
        hero.lockEquipment(id);
        hero.equip(id, MAIN_HAND);
        var copy = hero.copy();
        hero.equippedAt(OFF_HAND).orElseThrow().unlock();
        copy.unlockEquipment(id);
        assertThat(copy.equippedAt(MAIN_HAND).orElseThrow().isLocked()).isFalse();
        copy.unequip(MAIN_HAND);
        copy.removeEquipment(id);
        assertSlot(MAIN_HAND, id);
        assertSlot(OFF_HAND, id);
        hero.unequip(MAIN_HAND);
        var item = hero.equipmentInventory().get(id);
        assertThat(item.equipmentCode()).isEqualTo(" Steel ");
        assertThat(item.type()).isEqualTo(greatsword);
        assertThat(item.isLocked()).isTrue();
        assertThatThrownBy(() -> hero.removeEquipment(id)).isInstanceOf(EquipmentItemLockedException.class);
    }

    @Test void rejectsIncompleteClassificationAndWeaponsOutsideHands() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Weapon(null, ONE_HANDED));
        assertThatIllegalArgumentException().isThrownBy(() -> new Weapon(WeaponType.AXE, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new EquipmentItem(UUID.randomUUID(), "x", null));
        var id = add("large", greatsword);
        assertThatIllegalArgumentException().isThrownBy(() -> hero.equip(id, HEAD));
        assertThat(hero.equipmentInventory()).containsOnlyKeys(id);
    }
}
