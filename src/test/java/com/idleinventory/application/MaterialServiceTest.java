package com.idleinventory.application;

import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class MaterialServiceTest {

    private final AdventurerRepository repository = mock(AdventurerRepository.class);
    private final MaterialService service = new MaterialService(repository);
    private final UUID id = UUID.randomUUID();
    private final Adventurer adventurer = new Adventurer(id, "Ada");

    @Test
    void queryReturnsViewWithoutUpdating() {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));

        assertThat(service.getMaterial(id, "ORE")).isEqualTo(new MaterialView(id, "ORE", 0));
        verify(repository, never()).update(any());
    }

    @Test
    void acceptedMutationsExplicitlyUpdateRepository() {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));

        assertThat(service.addMaterial(id, "ORE", 5)).isEqualTo(new MaterialView(id, "ORE", 5));
        assertThat(service.consumeMaterial(id, "ORE", 3)).isEqualTo(new MaterialView(id, "ORE", 2));

        verify(repository, times(2)).update(adventurer);
    }

    @Test
    void rejectsNullIdForEveryOperationBeforeAccessingRepository() {
        assertThatThrownBy(() -> service.getMaterial(null, "ORE")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.addMaterial(null, "ORE", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.consumeMaterial(null, "ORE", 1)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void reportsMissingAdventurerForEveryOperation() {
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMaterial(id, "ORE")).isInstanceOf(AdventurerNotFoundException.class);
        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 1)).isInstanceOf(AdventurerNotFoundException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "ORE", 1)).isInstanceOf(AdventurerNotFoundException.class);
        verify(repository, never()).update(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void rejectsInvalidCodesWithoutUpdating(String code) {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));

        assertThatThrownBy(() -> service.getMaterial(id, code)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.addMaterial(id, code, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, code, 1)).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).update(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsInvalidAmountsWithoutUpdating(int amount) {
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));

        assertThatThrownBy(() -> service.addMaterial(id, "ORE", amount)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "ORE", amount)).isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).update(any());
    }

    @Test
    void rejectedStockOperationsNeverUpdateRepository() {
        adventurer.addMaterial("ORE", Integer.MAX_VALUE);
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));

        assertThatThrownBy(() -> service.addMaterial(id, "ORE", 1)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> service.consumeMaterial(id, "WOOD", 1)).isInstanceOf(IllegalStateException.class);
        verify(repository, never()).update(any());
        assertThat(adventurer.materialQuantity("ORE")).isEqualTo(Integer.MAX_VALUE);
    }
}
