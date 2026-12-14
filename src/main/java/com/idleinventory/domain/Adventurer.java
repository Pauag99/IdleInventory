package com.idleinventory.domain;

import java.util.UUID;
import java.util.SortedMap;

public final class Adventurer {

    private final UUID id;
    private final String name;
    private final MaterialWarehouse warehouse;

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
    }

    private Adventurer(Adventurer original) {
        this.id = original.id;
        this.name = original.name;
        this.warehouse = original.warehouse.copy();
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
