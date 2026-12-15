package com.idleinventory.support;

import java.util.UUID;
import com.idleinventory.application.EquipmentService;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.port.in.EquipmentView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.domain.EquipmentItemAlreadyExistsException;
import com.idleinventory.domain.EquipmentItemLockedException;
import com.idleinventory.domain.EquipmentItemNotFoundException;
import static org.assertj.core.api.Assertions.*;

public final class EquipmentUseCaseChecks {
    private EquipmentUseCaseChecks() {}
    public static void completeFlow(AdventurerRepository repository, UUID id, UUID otherId) {
        completeFlow(repository, id, otherId, new EquipmentService(repository));
    }
    public static void completeFlow(AdventurerRepository repository, UUID id, UUID otherId, EquipmentService service) {
        repository.register(new Adventurer(id, "Ada"));
        repository.register(new Adventurer(otherId, "Lin"));
        var materials = new MaterialService(repository);
        var key = UUID.randomUUID();
        materials.addMaterial(id, "ORE", 5, key);
        materials.consumeMaterial(id, "ORE", 2, UUID.randomUUID());
        var first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        var second = UUID.fromString("80000000-0000-0000-0000-000000000002");
        assertThat(service.getEquipmentInventory(id).equipment()).isEmpty();
        assertVersion(repository, id, 2);
        assertThat(service.addEquipment(id, first, " SWORD ")).isEqualTo(new EquipmentView(id, first, " SWORD ", false));
        service.addEquipment(id, second, " SWORD ");
        assertVersion(repository, id, 4);
        assertThat(service.getEquipmentInventory(id).equipment()).extracting(EquipmentView::equipmentId).containsExactly(second, first);
        assertThat(service.getEquipment(id, first).locked()).isFalse();
        service.unlockEquipment(id, first);
        assertVersion(repository, id, 4);
        assertThat(service.lockEquipment(id, first).locked()).isTrue();
        assertVersion(repository, id, 5);
        service.lockEquipment(id, first);
        assertThatThrownBy(() -> service.addEquipment(id, first, "OTHER")).isInstanceOf(EquipmentItemAlreadyExistsException.class);
        assertThatThrownBy(() -> service.removeEquipment(id, first)).isInstanceOf(EquipmentItemLockedException.class);
        var missing = UUID.randomUUID();
        assertThatThrownBy(() -> service.lockEquipment(id, missing)).isInstanceOf(EquipmentItemNotFoundException.class);
        assertThatThrownBy(() -> service.removeEquipment(id, missing)).isInstanceOf(EquipmentItemNotFoundException.class);
        assertVersion(repository, id, 5);
        service.addEquipment(otherId, first, "SHIELD");
        assertThat(service.getEquipment(otherId, first).locked()).isFalse();
        assertThat(service.getEquipment(id, first).locked()).isTrue();
        assertThat(materials.addMaterial(id, "ORE", 5, key).quantity()).isEqualTo(5);
        assertThat(materials.getMaterial(id, "ORE").quantity()).isEqualTo(3);
        assertVersion(repository, id, 5);
        assertThat(service.getEquipment(id, first).locked()).isTrue();
        service.unlockEquipment(id, first);
        assertVersion(repository, id, 6);
        service.removeEquipment(id, first);
        service.removeEquipment(id, second);
        assertVersion(repository, id, 8);
        assertThat(service.getEquipmentInventory(id).equipment()).isEmpty();
        assertThat(service.getEquipmentInventory(otherId).equipment()).hasSize(1);
        assertThat(materials.addMaterial(id, "ORE", 5, key).quantity()).isEqualTo(5);
        assertThat(materials.getMaterial(id, "ORE").quantity()).isEqualTo(3);
        assertVersion(repository, id, 8);
    }
    private static void assertVersion(AdventurerRepository repository, UUID id, long version) {
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(version);
    }
}
