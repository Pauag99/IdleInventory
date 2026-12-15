package com.idleinventory.application;

import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.application.port.out.VersionedAdventurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class MaterialServiceTest {

    @Test
    void propagatesConflictWithoutRetryingOrReturningSuccess() {
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 7)));
        doThrow(new AdventurerVersionConflictException(id)).when(repository).update(adventurer, 7);

        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 5, UUID.randomUUID())).isInstanceOf(AdventurerVersionConflictException.class);

        verify(repository).findVersionedById(id);
        verify(repository).update(adventurer, 7);
        verify(repository).executeMovement(any(), any());
        verifyNoMoreInteractions(repository);
    }

    private final AdventurerRepository repository = mock(AdventurerRepository.class);
    private final MaterialService service = new MaterialService(repository);
    private final UUID id = UUID.randomUUID();
    private final Adventurer adventurer = new Adventurer(id, "Ada");
    @org.junit.jupiter.api.BeforeEach
    @SuppressWarnings("unchecked")
    void emulateAtomicStorageBoundary() {
        when(repository.executeMovement(any(), any())).thenAnswer(invocation -> {
            var movement = (com.idleinventory.application.port.out.MaterialMovement) invocation.getArgument(0);
            var change = (java.util.function.Function<VersionedAdventurer, MaterialView>) invocation.getArgument(1);
            var snapshot = repository.findVersionedById(movement.adventurerId())
                    .orElseThrow(() -> new AdventurerNotFoundException(movement.adventurerId()));
            var result = change.apply(snapshot);
            repository.update(snapshot.adventurer(), snapshot.version());
            return result;
        });
    }

    @Test
    void queryReturnsViewWithoutUpdating() {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 0)));

        assertThat(service.getMaterial(id, "ORE")).isEqualTo(new MaterialView(id, "ORE", 0));
        verify(repository, never()).update(any(), anyLong());
    }

    @Test
    void acceptedMutationsExplicitlyUpdateRepository() {
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 0)),
                Optional.of(new VersionedAdventurer(adventurer, 1)));

        assertThat(service.addMaterial(id, "ORE", 5, UUID.randomUUID())).isEqualTo(new MaterialView(id, "ORE", 5));
        assertThat(service.consumeMaterial(id, "ORE", 3, UUID.randomUUID())).isEqualTo(new MaterialView(id, "ORE", 2));

        verify(repository).update(adventurer, 0);
        verify(repository).update(adventurer, 1);
    }

    @Test
    void rejectsNullIdForEveryOperationBeforeAccessingRepository() {
        assertThatThrownBy(() -> service.getMaterial(null, "ORE")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.addMaterial(null, "ORE", 1, UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.consumeMaterial(null, "ORE", 1, UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void reportsMissingAdventurerForEveryOperation() {
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMaterial(id, "ORE")).isInstanceOf(AdventurerNotFoundException.class);
        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 1, UUID.randomUUID())).isInstanceOf(AdventurerNotFoundException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "ORE", 1, UUID.randomUUID())).isInstanceOf(AdventurerNotFoundException.class);
        verify(repository, never()).update(any(), anyLong());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void rejectsInvalidCodesWithoutUpdating(String code) {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 0)));

        assertThatThrownBy(() -> service.getMaterial(id, code)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.addMaterial(id, code, 1, UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, code, 1, UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).update(any(), anyLong());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsInvalidAmountsWithoutUpdating(int amount) {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 0)));

        assertThatThrownBy(() -> service.addMaterial(id, "ORE", amount, UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "ORE", amount, UUID.randomUUID())).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).update(any(), anyLong());
    }

    @Test
    void rejectedStockOperationsNeverUpdateRepository() {
        adventurer.addMaterial("ORE", Integer.MAX_VALUE);
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));
        when(repository.findVersionedById(id)).thenReturn(Optional.of(new VersionedAdventurer(adventurer, 0)));

        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 1, UUID.randomUUID())).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "WOOD", 1, UUID.randomUUID())).isInstanceOf(IllegalStateException.class);
        verify(repository, never()).update(any(), anyLong());
        assertThat(adventurer.materialQuantity("ORE")).isEqualTo(Integer.MAX_VALUE);
    }
}
