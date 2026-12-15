package com.idleinventory.domain;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class AdventurerEquipmentTest {
    private final UUID itemId = UUID.randomUUID();

    @Test void newAdventurerHasIndependentEmptyEquipmentInventory() {
        var first = new Adventurer(UUID.randomUUID(), "Ada");
        var second = new Adventurer(UUID.randomUUID(), "Lin");
        assertThat(first.equipmentInventory()).isEmpty();
        first.addMaterial("ORE", 5);
        first.addEquipment(new EquipmentItem(itemId, " SWORD "));
        assertThat(second.equipmentInventory()).isEmpty();
        assertThat(first.materialQuantity("ORE")).isEqualTo(5);
        assertThat(first.getEquipment(itemId).equipmentCode()).isEqualTo(" SWORD ");
    }

    @Test void delegatesDuplicateLockAndRemovalRulesWithoutExposingMutableState() {
        var adventurer = new Adventurer(UUID.randomUUID(), "Ada");
        var item = new EquipmentItem(itemId, "SWORD");
        item.lock();
        adventurer.addEquipment(item);
        item.unlock();
        adventurer.getEquipment(itemId).unlock();
        adventurer.equipmentInventory().get(itemId).unlock();
        assertThatThrownBy(() -> adventurer.removeEquipment(itemId)).isInstanceOf(EquipmentItemLockedException.class);
        assertThatThrownBy(() -> adventurer.addEquipment(new EquipmentItem(itemId, "OTHER")))
                .isInstanceOf(EquipmentItemAlreadyExistsException.class);
        assertThat(adventurer.getEquipment(itemId).isLocked()).isTrue();
        assertThat(adventurer.getEquipment(itemId).equipmentCode()).isEqualTo("SWORD");
        adventurer.unlockEquipment(itemId);
        adventurer.lockEquipment(itemId);
        adventurer.unlockEquipment(itemId);
        adventurer.removeEquipment(itemId);
        assertThat(adventurer.equipmentInventory()).isEmpty();
        assertThatThrownBy(() -> adventurer.getEquipment(itemId)).isInstanceOf(EquipmentItemNotFoundException.class);
        assertThatThrownBy(() -> adventurer.addEquipment(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adventurer.lockEquipment(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void copyPreservesCompleteStateWithoutSharingMaterialsOrEquipment() {
        var original = new Adventurer(UUID.randomUUID(), "Ada");
        original.addMaterial("ORE", 5);
        original.addEquipment(new EquipmentItem(itemId, "SWORD"));
        original.lockEquipment(itemId);
        var copy = original.copy();
        assertThat(copy.id()).isEqualTo(original.id());
        assertThat(copy.name()).isEqualTo(original.name());
        assertThat(copy.materialInventory()).isEqualTo(original.materialInventory());
        assertThat(copy.getEquipment(itemId).isLocked()).isTrue();

        copy.unlockEquipment(itemId);
        copy.removeEquipment(itemId);
        copy.consumeMaterial("ORE", 2);
        var added = UUID.randomUUID();
        original.addEquipment(new EquipmentItem(added, "SHIELD"));
        assertThat(original.getEquipment(itemId).isLocked()).isTrue();
        assertThat(original.materialQuantity("ORE")).isEqualTo(5);
        assertThat(copy.equipmentInventory()).isEmpty();
        assertThat(copy.materialQuantity("ORE")).isEqualTo(3);
    }
}
