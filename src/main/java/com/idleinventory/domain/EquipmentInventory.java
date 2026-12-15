package com.idleinventory.domain;

import java.util.Collections;
import java.util.Map;
import java.util.HashMap;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;

public final class EquipmentInventory {

    private final Map<UUID, EquipmentItem> items = new HashMap<>();

    public EquipmentInventory copy() {
        var copy = new EquipmentInventory();
        items.values().forEach(copy::add);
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
        items.forEach((id, item) -> snapshot.put(id, item.copy()));
        return Collections.unmodifiableSortedMap(snapshot);
    }

    public void lock(UUID id) {
        find(id).lock();
    }

    public void unlock(UUID id) {
        find(id).unlock();
    }

    public void remove(UUID id) {
        var item = find(id);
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
