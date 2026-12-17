package com.idleinventory.domain;

import java.util.Set;

import static com.idleinventory.domain.EquipmentSlot.*;

public sealed interface EquipmentType {
    Set<EquipmentSlot> slotsFor(EquipmentSlot target);

    enum Gear implements EquipmentType {
        UNCLASSIFIED, SHIELD(OFF_HAND), HELMET(HEAD), CHEST_ARMOR(CHEST),
        BOOTS(FEET), RING(RING_LEFT, RING_RIGHT), COLLAR(NECKLACE);

        private final Set<EquipmentSlot> slots;

        Gear(EquipmentSlot... slots) {
            this.slots = Set.of(slots);
        }

        @Override
        public Set<EquipmentSlot> slotsFor(EquipmentSlot target) {
            return slots.contains(target) ? Set.of(target) : Set.of();
        }
    }

    enum WeaponType { SWORD, AXE, BOW, DAGGER, STAFF, SPEAR, HAMMER }

    enum Grip { ONE_HANDED, TWO_HANDED }

    record Weapon(WeaponType type, Grip grip) implements EquipmentType {
        public Weapon {
            if (type == null || grip == null) {
                throw new IllegalArgumentException("Weapon type and grip are required");
            }
        }

        @Override
        public Set<EquipmentSlot> slotsFor(EquipmentSlot target) {
            if (target != MAIN_HAND && target != OFF_HAND) {
                return Set.of();
            }
            return grip == Grip.TWO_HANDED ? Set.of(MAIN_HAND, OFF_HAND) : Set.of(target);
        }
    }
}
