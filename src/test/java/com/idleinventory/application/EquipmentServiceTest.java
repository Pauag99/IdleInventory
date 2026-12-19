package com.idleinventory.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.port.in.EquipmentInventoryView;
import com.idleinventory.application.port.in.EquipmentView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.domain.EquipmentItem;
import com.idleinventory.domain.EquipmentSlot;
import com.idleinventory.domain.EquipmentType;
import com.idleinventory.domain.EquipmentItemAlreadyExistsException;
import com.idleinventory.domain.EquipmentItemLockedException;
import com.idleinventory.domain.EquipmentItemNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EquipmentServiceTest {
    private final AdventurerRepository repository = mock(AdventurerRepository.class);
    private final EquipmentService service = new EquipmentService(repository);
    private final UUID id = UUID.randomUUID();
    private final UUID itemId = UUID.randomUUID();
    private final Adventurer adventurer = new Adventurer(id, "Ada");

    @Test void activeViewIsAnImmutableSnapshotFromASingleRead() {
        adventurer.addEquipment(new EquipmentItem(itemId, "CAP", EquipmentType.Gear.HELMET));
        adventurer.equip(itemId, EquipmentSlot.HEAD);
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        var view = service.getActiveEquipment(id);
        adventurer.unequip(EquipmentSlot.HEAD);
        assertThat(view.adventurerId()).isEqualTo(id);
        assertThat(view.slots().get(EquipmentSlot.HEAD)).contains(
                new EquipmentView(id, itemId, "CAP", false, EquipmentType.Gear.HELMET));
        assertThatThrownBy(() -> view.slots().clear()).isInstanceOf(UnsupportedOperationException.class);
        verify(repository).findById(id);
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void slotChangesPropagateConflictsWithoutRetry(boolean unequip) {
        adventurer.addEquipment(new EquipmentItem(itemId, "CAP", EquipmentType.Gear.HELMET));
        if (unequip) adventurer.equip(itemId, EquipmentSlot.HEAD);
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 7)));
        doThrow(new AdventurerVersionConflictException(id)).when(repository).update(adventurer, 7);
        assertThatThrownBy(() -> {
            if (unequip) service.unequipItem(id, EquipmentSlot.HEAD);
            else service.equipItem(id, itemId, EquipmentSlot.HEAD);
        }).isInstanceOf(AdventurerVersionConflictException.class);
        verify(repository).findVersionedById(id);
        verify(repository).update(adventurer, 7);
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest @ValueSource(strings = {"add", "lock", "unlock", "remove"})
    void effectiveChangesSaveOnceWithTheReadVersion(String operation) {
        prepareMutation(operation);
        var result = invoke(operation, id, itemId);
        verify(repository).findVersionedById(id);
        verify(repository).update(adventurer, 7);
        verifyNoMoreInteractions(repository);
        if (operation.equals("remove")) {
            assertThat(result).isNull();
            assertThat(adventurer.equipmentInventory()).isEmpty();
        } else {
            assertThat(result).isEqualTo(new EquipmentView(id, itemId, " SWORD ", operation.equals("lock")));
        }
    }

    @ParameterizedTest @ValueSource(strings = {"add", "lock", "unlock", "remove"})
    void conflictsPropagateWithoutRetryOrSuccessfulResult(String operation) {
        prepareMutation(operation);
        doThrow(new AdventurerVersionConflictException(id)).when(repository).update(adventurer, 7);
        assertThatThrownBy(() -> invoke(operation, id, itemId)).isInstanceOf(AdventurerVersionConflictException.class);
        verify(repository).findVersionedById(id);
        verify(repository).update(adventurer, 7);
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void requestingExistingLockStateDoesNotSave(boolean locked) {
        adventurer.addEquipment(new EquipmentItem(itemId, " SWORD "));
        if (locked) adventurer.lockEquipment(itemId);
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 9)));
        var result = locked ? service.lockEquipment(id, itemId) : service.unlockEquipment(id, itemId);
        assertThat(result).isEqualTo(new EquipmentView(id, itemId, " SWORD ", locked));
        verify(repository).findVersionedById(id);
        verifyNoMoreInteractions(repository);
    }

    @Test void queriesReturnImmutableDetachedViewsInNaturalUuidOrderWithoutSaving() {
        var negative = UUID.fromString("80000000-0000-0000-0000-000000000001");
        var positive = UUID.fromString("00000000-0000-0000-0000-000000000001");
        adventurer.addEquipment(new EquipmentItem(positive, " SWORD "));
        adventurer.addEquipment(new EquipmentItem(negative, "sword"));
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        var piece = service.getEquipment(id, positive);
        var listed = service.getEquipmentInventory(id);
        assertThat(listed.adventurerId()).isEqualTo(id);
        assertThat(listed.equipment()).containsExactly(new EquipmentView(id, negative, "sword", false), piece);
        assertThatThrownBy(() -> listed.equipment().clear()).isInstanceOf(UnsupportedOperationException.class);
        adventurer.lockEquipment(positive);
        adventurer.removeEquipment(negative);
        assertThat(piece.locked()).isFalse();
        assertThat(listed.equipment()).hasSize(2);
        assertThat(listed.equipment().get(1).locked()).isFalse();
        verify(repository, times(2)).findById(id);
        verifyNoMoreInteractions(repository);
    }

    @Test void emptyInventoryReturnsEmptyImmutableCollectionAndDefensivelyCopiesLists() {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        assertThat(service.getEquipmentInventory(id).equipment()).isEmpty();
        var source = new ArrayList<>(List.of(new EquipmentView(id, itemId, "SWORD", false)));
        var view = new EquipmentInventoryView(id, source);
        source.clear();
        assertThat(view.equipment()).hasSize(1);
        assertThatThrownBy(() -> view.equipment().clear()).isInstanceOf(UnsupportedOperationException.class);
        verify(repository).findById(id);
        verifyNoMoreInteractions(repository);
    }

    @ParameterizedTest @ValueSource(strings = {"add", "get", "list", "lock", "unlock", "remove"})
    void rejectsNullAdventurerBeforeAccessingRepository(String operation) {
        assertThatThrownBy(() -> invoke(operation, null, itemId)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @ParameterizedTest @ValueSource(strings = {"add", "get", "lock", "unlock", "remove"})
    void rejectsNullPieceBeforeAccessingRepository(String operation) {
        assertThatThrownBy(() -> invoke(operation, id, null)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\t", "\n", "\u2003"})
    void rejectsInvalidCodesWithoutRepositoryAccess(String code) {
        assertThatThrownBy(() -> service.addEquipment(id, itemId, code)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @ParameterizedTest @ValueSource(strings = {"add", "get", "list", "lock", "unlock", "remove"})
    void missingAdventurerIsReportedWithoutSaving(String operation) {
        assertThatThrownBy(() -> invoke(operation, id, itemId)).isInstanceOf(AdventurerNotFoundException.class);
        verify(repository, never()).update(any(), anyLong());
    }

    @ParameterizedTest @ValueSource(strings = {"get", "lock", "unlock", "remove"})
    void missingPieceIsReportedWithoutSaving(String operation) {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 7)));
        assertThatThrownBy(() -> invoke(operation, id, itemId)).isInstanceOf(EquipmentItemNotFoundException.class);
        verify(repository, never()).update(any(), anyLong());
        assertThat(adventurer.equipmentInventory()).isEmpty();
    }

    @Test void duplicateAndLockedRemovalKeepOriginalStateWithoutSaving() {
        adventurer.addEquipment(new EquipmentItem(itemId, "ORIGINAL"));
        adventurer.lockEquipment(itemId);
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 7)));
        assertThatThrownBy(() -> service.addEquipment(id, itemId, "REPLACEMENT"))
                .isInstanceOf(EquipmentItemAlreadyExistsException.class);
        assertThatThrownBy(() -> service.removeEquipment(id, itemId)).isInstanceOf(EquipmentItemLockedException.class);
        assertThat(adventurer.getEquipment(itemId).equipmentCode()).isEqualTo("ORIGINAL");
        assertThat(adventurer.getEquipment(itemId).isLocked()).isTrue();
        verify(repository, never()).update(any(), anyLong());
    }

    private void prepareMutation(String operation) {
        if (!operation.equals("add")) adventurer.addEquipment(new EquipmentItem(itemId, " SWORD "));
        if (operation.equals("unlock")) adventurer.lockEquipment(itemId);
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 7)));
    }
    private Object invoke(String operation, UUID adventurerId, UUID equipmentId) {
        return switch (operation) {
            case "add" -> service.addEquipment(adventurerId, equipmentId, " SWORD ");
            case "get" -> service.getEquipment(adventurerId, equipmentId);
            case "list" -> service.getEquipmentInventory(adventurerId);
            case "lock" -> service.lockEquipment(adventurerId, equipmentId);
            case "unlock" -> service.unlockEquipment(adventurerId, equipmentId);
            case "remove" -> { service.removeEquipment(adventurerId, equipmentId); yield null; }
            default -> throw new IllegalArgumentException(operation);
        };
    }
}
