package com.idleinventory.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

public final class EquipmentInventory {

    private final Map<UUID, EquipmentItem> items = new HashMap<>();
    private final Map<EquipmentSlot, UUID> equipped = new EnumMap<>(EquipmentSlot.class);

    public EquipmentInventory copy() {
        var copy = new EquipmentInventory();
        items.values().forEach(copy::add);
        copy.equipped.putAll(equipped);
        return copy;
    }

    public void add(EquipmentItem item) {
        if (item == null) {
            throw new IllegalArgumentException("Equipment item must not be null");
        }
        if (items.containsKey(item.id())) {
            throw new EquipmentItemAlreadyExistsException(item.id());
        }
        items.put(item.id(), item.copy());
    }

    public EquipmentItem get(UUID id) {
        return find(id).copy();
    }

    /** Returns an ordered, detached snapshot; mutating its pieces never changes this inventory. */
    public SortedMap<UUID, EquipmentItem> inventory() {
        var snapshot = new TreeMap<UUID, EquipmentItem>();
        items.forEach((id, item) -> {
            if (!equipped.containsValue(id)) {
                snapshot.put(id, item.copy());
            }
        });
        return Collections.unmodifiableSortedMap(snapshot);
    }

    public Optional<EquipmentItem> equippedAt(EquipmentSlot slot) {
        requireSlot(slot);
        return Optional.ofNullable(equipped.get(slot)).map(this::get);
    }

    public void equip(UUID id, EquipmentSlot slot) {
        requireSlot(slot);
        var targets = find(id).type().slotsFor(slot);
        if (targets.isEmpty()) {
            throw new IllegalArgumentException("Equipment item is incompatible with " + slot);
        }
        if (equipped.containsValue(id)) {
            throw new IllegalStateException("Equipment item is already equipped: " + id);
        }

        // Release all slots of each displaced piece before assigning either hand.
        targets.forEach(this::unequip);
        targets.forEach(target -> equipped.put(target, id));
    }

    public void unequip(EquipmentSlot slot) {
        requireSlot(slot);
        var id = equipped.get(slot);
        if (id != null) {
            equipped.values().removeIf(id::equals);
        }
    }

    private static void requireSlot(EquipmentSlot slot) {
        if (slot == null) {
            throw new IllegalArgumentException("Equipment slot must not be null");
        }
    }

    public void lock(UUID id) {
        find(id).lock();
    }

    public void unlock(UUID id) {
        find(id).unlock();
    }

    public void remove(UUID id) {
        var item = find(id);
        if (equipped.containsValue(id)) {
            throw new IllegalStateException("Equipped item cannot be removed: " + id);
        }
        if (item.isLocked()) {
            throw new EquipmentItemLockedException(id);
        }
        items.remove(id);
    }

    private EquipmentItem find(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Equipment item id must not be null");
        }
        var item = items.get(id);
        if (item == null) {
            throw new EquipmentItemNotFoundException(id);
        }
        return item;
    }
}
