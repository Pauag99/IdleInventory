package com.idleinventory.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.port.in.GetMaterialInventoryUseCase;
import com.idleinventory.application.port.in.MaterialInventoryItem;
import com.idleinventory.application.port.in.MaterialInventoryView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class MaterialInventoryTest {

    private final AdventurerRepository repository = mock(AdventurerRepository.class);
    private final GetMaterialInventoryUseCase useCase = new MaterialService(repository);

    @Test
    void returnsEmptyInventoryWithoutUpdating() {
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.of(new Adventurer(id, "Ada")));

        assertThat(useCase.getInventory(id)).isEqualTo(new MaterialInventoryView(id, List.of()));
        verify(repository, never()).update(any(), anyLong());
    }

    @Test
    void returnsOrderedImmutableSnapshotWithoutChangingDomain() {
        var id = UUID.randomUUID();
        var adventurer = new Adventurer(id, "Ada");
        adventurer.addMaterial("WOOD", 7);
        adventurer.addMaterial("ORE", 5);
        adventurer.addMaterial("STONE", 2);
        adventurer.consumeMaterial("STONE", 2);
        when(repository.findById(id)).thenReturn(Optional.of(adventurer));

        var result = useCase.getInventory(id);

        assertThat(result.materials()).containsExactly(new MaterialInventoryItem("ORE", 5),
                new MaterialInventoryItem("WOOD", 7));
        assertThatThrownBy(() -> result.materials().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThat(adventurer.materialQuantity("ORE")).isEqualTo(5);
        adventurer.consumeMaterial("ORE", 5);
        assertThat(result.materials().getFirst().quantity()).isEqualTo(5);
        verify(repository, never()).update(any(), anyLong());
    }

    @Test
    void viewDefensivelyCopiesCallerList() {
        var items = new ArrayList<MaterialInventoryItem>();
        items.add(new MaterialInventoryItem("ORE", 5));
        var view = new MaterialInventoryView(UUID.randomUUID(), items);
        items.clear();

        assertThat(view.materials()).containsExactly(new MaterialInventoryItem("ORE", 5));
    }

    @Test
    void rejectsNullIdBeforeAccessingRepository() {
        assertThatThrownBy(() -> useCase.getInventory(null)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void reportsMissingAdventurer() {
        var id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.getInventory(id)).isInstanceOf(AdventurerNotFoundException.class);
        verify(repository, never()).update(any(), anyLong());
    }
}
