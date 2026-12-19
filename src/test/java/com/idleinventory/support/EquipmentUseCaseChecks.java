package com.idleinventory.support;

import java.util.UUID;
import com.idleinventory.application.EquipmentService;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.port.in.EquipmentView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.domain.EquipmentType;
import static com.idleinventory.domain.EquipmentSlot.*;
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
        activeEquipment(repository, service, id, first, second);
        assertThat(materials.addMaterial(id, "ORE", 5, key).quantity()).isEqualTo(5);
        assertThat(materials.getMaterial(id, "ORE").quantity()).isEqualTo(3);
    }

    private static void activeEquipment(AdventurerRepository repository, EquipmentService service,
                                        UUID id, UUID weaponId, UUID ringId) {
        var empty = service.getActiveEquipment(id);
        assertThat(empty.slots()).hasSize(8);
        assertThat(empty.slots().values()).allMatch(java.util.Optional::isEmpty);
        service.unequipItem(id, HEAD);
        assertVersion(repository, id, 8);

        var type = new EquipmentType.Weapon(EquipmentType.WeaponType.BOW, EquipmentType.Grip.TWO_HANDED);
        var bow = service.addEquipment(id, weaponId, "BOW", type);
        assertThat(bow.type()).isEqualTo(type);
        var ring = service.addEquipment(id, ringId, "RING", EquipmentType.Gear.RING);
        var legacy = service.addEquipment(id, UUID.randomUUID(), "BOW");
        assertThat(legacy.type()).isEqualTo(EquipmentType.Gear.UNCLASSIFIED);
        service.equipItem(id, ringId, RING_RIGHT);
        service.equipItem(id, weaponId, OFF_HAND);
        var active = service.getActiveEquipment(id);
        assertThat(active.slots().get(MAIN_HAND)).contains(bow);
        assertThat(active.slots().get(OFF_HAND)).contains(bow);
        assertThat(active.slots().get(RING_RIGHT)).contains(ring);
        assertThat(active.slots().get(RING_LEFT)).isEmpty();
        assertThat(service.getEquipmentInventory(id).equipment()).containsExactly(legacy);
        assertThatIllegalArgumentException().isThrownBy(() -> service.equipItem(id, legacy.equipmentId(), MAIN_HAND));
        assertThatIllegalArgumentException().isThrownBy(() -> service.equipItem(id, ringId, MAIN_HAND));
        assertThatIllegalStateException().isThrownBy(() -> service.equipItem(id, ringId, RING_LEFT));
        assertThatIllegalStateException().isThrownBy(() -> service.removeEquipment(id, weaponId));
        assertThat(service.getActiveEquipment(id)).isEqualTo(active);
        assertVersion(repository, id, 13);

        var locked = service.lockEquipment(id, weaponId);
        assertThat(locked.type()).isEqualTo(type);
        var shield = service.addEquipment(id, UUID.randomUUID(), "SHIELD", EquipmentType.Gear.SHIELD);
        service.equipItem(id, shield.equipmentId(), OFF_HAND);
        var replaced = service.getActiveEquipment(id);
        assertThat(replaced.slots().get(MAIN_HAND)).isEmpty();
        assertThat(replaced.slots().get(OFF_HAND)).contains(shield);
        assertThat(service.getEquipmentInventory(id).equipment()).containsExactlyInAnyOrder(locked, legacy);
        service.equipItem(id, weaponId, MAIN_HAND);
        service.unequipItem(id, OFF_HAND);
        service.unequipItem(id, RING_RIGHT);
        assertThat(service.getActiveEquipment(id)).isEqualTo(empty);
        assertThat(service.getEquipmentInventory(id).equipment()).containsExactlyInAnyOrder(locked, legacy, ring, shield);
        assertVersion(repository, id, 19);
    }

    private static void assertVersion(AdventurerRepository repository, UUID id, long version) {
        assertThat(repository.findVersionedById(id).orElseThrow().version()).isEqualTo(version);
    }
}
