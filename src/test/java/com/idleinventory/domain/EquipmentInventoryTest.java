package com.idleinventory.domain;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EquipmentInventoryTest {

    private final EquipmentInventory inventory = new EquipmentInventory();
    private final UUID firstId = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID secondId = UUID.fromString("80000000-0000-0000-0000-000000000002");

    @Test
    void startsEmpty() {
        assertThat(inventory.inventory()).isEmpty();
    }

    @Test
    void storesSameTypeAsSeparatePiecesInNaturalUuidOrder() {
        inventory.add(new EquipmentItem(firstId, " SWORD "));
        inventory.add(new EquipmentItem(secondId, " SWORD "));

        // Natural UUID ordering is signed and is not the lexicographic order of its text.
        assertThat(inventory.inventory().keySet()).containsExactly(secondId, firstId);
        assertPiece(inventory.get(firstId), firstId, " SWORD ", false);
        assertPiece(inventory.get(secondId), secondId, " SWORD ", false);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesInitialLockAndDoesNotShareAddedItem(boolean locked) {
        var original = new EquipmentItem(firstId, "SWORD");
        if (locked) original.lock();
        inventory.add(original);
        assertPiece(inventory.get(firstId), firstId, "SWORD", locked);

        if (locked) original.unlock(); else original.lock();
        assertPiece(inventory.get(firstId), firstId, "SWORD", locked);
        inventory.lock(firstId);
        assertThat(original.isLocked()).isEqualTo(!locked);
        inventory.unlock(firstId);
        assertThat(original.isLocked()).isEqualTo(!locked);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void duplicatePreservesOriginalCodeLockAndOtherPieces(boolean locked) {
        var original = new EquipmentItem(firstId, "SWORD");
        if (locked) original.lock();
        inventory.add(original);
        inventory.add(new EquipmentItem(secondId, "SHIELD"));
        var duplicate = new EquipmentItem(firstId, "OTHER");
        if (!locked) duplicate.lock();

        assertThatThrownBy(() -> inventory.add(duplicate)).isInstanceOf(EquipmentItemAlreadyExistsException.class);

        assertThat(inventory.inventory()).hasSize(2);
        assertPiece(inventory.get(firstId), firstId, "SWORD", locked);
        assertPiece(inventory.get(secondId), secondId, "SHIELD", false);
    }

    @Test
    void queriedItemCannotBypassLockOrChangeInventory() {
        inventory.add(new EquipmentItem(firstId, "SWORD"));
        inventory.get(firstId).lock();
        assertThat(inventory.get(firstId).isLocked()).isFalse();
        inventory.lock(firstId);
        inventory.get(firstId).unlock();

        assertThatThrownBy(() -> inventory.remove(firstId)).isInstanceOf(EquipmentItemLockedException.class);
        assertThat(inventory.get(firstId).isLocked()).isTrue();
    }

    @Test
    void listingIsStructurallyUnmodifiableAndPiecesAreDetached() {
        inventory.add(new EquipmentItem(firstId, "SWORD"));
        inventory.lock(firstId);
        var snapshot = inventory.inventory();

        assertThatThrownBy(snapshot::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> snapshot.remove(firstId)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> snapshot.put(secondId, new EquipmentItem(secondId, "SHIELD")))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> snapshot.entrySet().iterator().next().setValue(new EquipmentItem(firstId, "OTHER")))
                .isInstanceOf(UnsupportedOperationException.class);
        snapshot.get(firstId).unlock();

        assertPiece(inventory.get(firstId), firstId, "SWORD", true);
        assertThat(inventory.inventory().get(firstId).isLocked()).isTrue();
    }

    @Test
    void oldSnapshotsDoNotChangeAfterInventoryMutations() {
        inventory.add(new EquipmentItem(firstId, "SWORD"));
        var listed = inventory.inventory();
        var queried = inventory.get(firstId);

        inventory.lock(firstId);
        inventory.add(new EquipmentItem(secondId, "SHIELD"));
        assertThat(listed.keySet()).containsExactly(firstId);
        assertPiece(listed.get(firstId), firstId, "SWORD", false);
        assertPiece(queried, firstId, "SWORD", false);
        inventory.unlock(firstId);
        inventory.remove(firstId);
        assertThat(listed.keySet()).containsExactly(firstId);
        assertPiece(listed.get(firstId), firstId, "SWORD", false);
    }

    @Test
    void repeatedLockTransitionsPreserveIdentityAndOtherPieces() {
        inventory.add(new EquipmentItem(firstId, " SWORD "));
        inventory.add(new EquipmentItem(secondId, "SHIELD"));
        inventory.unlock(firstId);
        inventory.unlock(firstId);
        assertPiece(inventory.get(firstId), firstId, " SWORD ", false);
        inventory.lock(firstId);
        inventory.lock(firstId);
        assertPiece(inventory.get(firstId), firstId, " SWORD ", true);
        inventory.unlock(firstId);
        inventory.unlock(firstId);
        assertPiece(inventory.get(firstId), firstId, " SWORD ", false);
        assertPiece(inventory.get(secondId), secondId, "SHIELD", false);
    }

    @Test
    void lockedRemovalPreservesInventoryAndUnlockedRemovalOnlyRemovesTarget() {
        inventory.add(new EquipmentItem(firstId, "SWORD"));
        inventory.add(new EquipmentItem(secondId, "SHIELD"));
        inventory.lock(firstId);
        assertThatThrownBy(() -> inventory.remove(firstId)).isInstanceOf(EquipmentItemLockedException.class);
        assertThat(inventory.inventory()).hasSize(2);
        assertPiece(inventory.get(firstId), firstId, "SWORD", true);
        assertPiece(inventory.get(secondId), secondId, "SHIELD", false);

        inventory.unlock(firstId);
        inventory.remove(firstId);
        assertThat(inventory.inventory().keySet()).containsExactly(secondId);
        assertThatThrownBy(() -> inventory.get(firstId)).isInstanceOf(EquipmentItemNotFoundException.class);
        assertPiece(inventory.get(secondId), secondId, "SHIELD", false);
        inventory.remove(secondId);
        assertThat(inventory.inventory()).isEmpty();
    }

    @Test
    void rejectsNullItemAndNullOrMissingIdsWithoutChangingExistingPieces() {
        inventory.add(new EquipmentItem(firstId, "SWORD"));
        inventory.lock(firstId);
        assertThatThrownBy(() -> inventory.add(null)).isInstanceOf(IllegalArgumentException.class);
        List<Consumer<UUID>> operations = List.of(inventory::get, inventory::lock, inventory::unlock, inventory::remove);
        for (var operation : operations) {
            assertThatThrownBy(() -> operation.accept(null)).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> operation.accept(secondId)).isInstanceOf(EquipmentItemNotFoundException.class);
            assertThat(inventory.inventory().keySet()).containsExactly(firstId);
            assertPiece(inventory.get(firstId), firstId, "SWORD", true);
        }
    }

    private static void assertPiece(EquipmentItem item, UUID id, String code, boolean locked) {
        assertThat(item.id()).isEqualTo(id);
        assertThat(item.equipmentCode()).isEqualTo(code);
        assertThat(item.isLocked()).isEqualTo(locked);
    }
}
