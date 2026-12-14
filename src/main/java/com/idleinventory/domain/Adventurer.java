package com.idleinventory.domain;

import java.util.UUID;

public final class Adventurer {

    private final UUID id;
    private final String name;
    private final MaterialWarehouse warehouse = new MaterialWarehouse();

    public Adventurer(UUID id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Adventurer name must not be null or blank");
        }
        this.id = id;
        this.name = name;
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

    public void addMaterial(String materialCode, int amount) {
        warehouse.add(materialCode, amount);
    }

    public void consumeMaterial(String materialCode, int amount) {
        warehouse.consume(materialCode, amount);
    }
}
