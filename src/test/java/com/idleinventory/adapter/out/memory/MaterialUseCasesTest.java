package com.idleinventory.adapter.out.memory;

import java.util.UUID;

import com.idleinventory.application.AdventurerService;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.port.in.MaterialView;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MaterialUseCasesTest {

    private final InMemoryAdventurerRepository repository = new InMemoryAdventurerRepository();
    private final AdventurerService adventurers = new AdventurerService(repository);
    private final MaterialService materials = new MaterialService(repository);
    private final UUID id = UUID.randomUUID();

    @Test
    void changesPersistAcrossServiceInstancesAndResultsRemainSnapshots() {
        adventurers.create(id, "Ada");
        assertThat(materials.getMaterial(id, "ORE").quantity()).isZero();

        var added = materials.addMaterial(id, "ORE", 5);
        var otherService = new MaterialService(repository);
        assertThat(otherService.getMaterial(id, "ORE")).isEqualTo(new MaterialView(id, "ORE", 5));
        assertThat(otherService.consumeMaterial(id, "ORE", 3).quantity()).isEqualTo(2);
        assertThat(materials.getMaterial(id, "ORE").quantity()).isEqualTo(2);
        assertThat(added.quantity()).isEqualTo(5);
        materials.consumeMaterial(id, "ORE", 2);
        assertThat(otherService.getMaterial(id, "ORE").quantity()).isZero();
    }

    @Test
    void operationsAndRejectionsPreserveOtherMaterialsAndAdventurers() {
        var otherId = UUID.randomUUID();
        adventurers.create(id, "Ada");
        adventurers.create(otherId, "Lin");
        materials.addMaterial(id, "ORE", 5);
        materials.addMaterial(id, "WOOD", 7);
        materials.addMaterial(otherId, "ORE", 9);
        materials.consumeMaterial(id, "ORE", 3);

        assertThatThrownBy(() -> materials.consumeMaterial(id, "ORE", 3)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> materials.addMaterial(id, "ORE", 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> materials.consumeMaterial(id, "WOOD", -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> materials.addMaterial(id, " ", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(materials.getMaterial(id, "ORE").quantity()).isEqualTo(2);
        assertThat(materials.getMaterial(id, "WOOD").quantity()).isEqualTo(7);
        assertThat(materials.getMaterial(otherId, "ORE").quantity()).isEqualTo(9);
    }

    @Test
    void overflowAndMissingStockDoNotPersistChanges() {
        adventurers.create(id, "Ada");
        materials.addMaterial(id, "ORE", Integer.MAX_VALUE);

        assertThatThrownBy(() -> materials.addMaterial(id, "ORE", 1)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> materials.consumeMaterial(id, "WOOD", 1)).isInstanceOf(IllegalStateException.class);

        assertThat(materials.getMaterial(id, "ORE").quantity()).isEqualTo(Integer.MAX_VALUE);
        assertThat(materials.getMaterial(id, "WOOD").quantity()).isZero();
    }
}
