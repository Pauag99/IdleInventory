package com.idleinventory.domain;

import java.util.UUID;
import java.util.Optional;
import java.util.SortedMap;

public final class Adventurer {

    private final UUID id;
    private final String name;
    private final MaterialWarehouse warehouse;
    private final EquipmentInventory equipment;

    public Adventurer(UUID id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Adventurer name must not be null or blank");
        }
        this.id = id;
        this.name = name;
        this.warehouse = new MaterialWarehouse();
        this.equipment = new EquipmentInventory();
    }

    private Adventurer(Adventurer original) {
        this.id = original.id;
        this.name = original.name;
        this.warehouse = original.warehouse.copy();
        this.equipment = original.equipment.copy();
    }

    public Adventurer copy() {
        return new Adventurer(this);
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int materialQuantity(String materialCode) {
        return warehouse.quantity(materialCode);
    }

    public void addEquipment(EquipmentItem item) {
        equipment.add(item);
    }

    public EquipmentItem getEquipment(UUID itemId) {
        return equipment.get(itemId);
    }

    public Optional<EquipmentItem> equippedAt(EquipmentSlot slot) {
        return equipment.equippedAt(slot);
    }

    public void equip(UUID itemId, EquipmentSlot slot) {
        equipment.equip(itemId, slot);
    }

    public void unequip(EquipmentSlot slot) {
        equipment.unequip(slot);
    }

    public SortedMap<UUID, EquipmentItem> equipmentInventory() {
        return equipment.inventory();
    }

    public void lockEquipment(UUID itemId) {
        equipment.lock(itemId);
    }

    public void unlockEquipment(UUID itemId) {
        equipment.unlock(itemId);
    }

    public void removeEquipment(UUID itemId) {
        equipment.remove(itemId);
    }

    public SortedMap<String, Integer> materialInventory() {
        return warehouse.inventory();
    }

    public void addMaterial(String materialCode, int amount) {
        warehouse.add(materialCode, amount);
    }

    public void consumeMaterial(String materialCode, int amount) {
        warehouse.consume(materialCode, amount);
    }
}
