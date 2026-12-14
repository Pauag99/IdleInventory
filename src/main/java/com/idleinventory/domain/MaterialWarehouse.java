package com.idleinventory.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

public final class MaterialWarehouse {

    private final Map<String, MaterialStock> stocks = new HashMap<>();

    public SortedMap<String, Integer> inventory() {
        var snapshot = new TreeMap<String, Integer>();
        stocks.forEach((code, stock) -> {
            if (stock.quantity() > 0) {
                snapshot.put(code, stock.quantity());
            }
        });
        return Collections.unmodifiableSortedMap(snapshot);
    }

    public MaterialWarehouse copy() {
        var copy = new MaterialWarehouse();
        stocks.forEach((code, stock) -> {
            if (stock.quantity() > 0) {
                copy.add(code, stock.quantity());
            }
        });
        return copy;
    }

    public int quantity(String materialCode) {
        requireValidCode(materialCode);
        var stock = stocks.get(materialCode);
        return stock == null ? 0 : stock.quantity();
    }

    public void add(String materialCode, int amount) {
        requireValidCode(materialCode);
        var stock = stocks.get(materialCode);
        if (stock == null) {
            var newStock = new MaterialStock();
            newStock.add(amount);
            stocks.put(materialCode, newStock);
        } else {
            stock.add(amount);
        }
    }

    public void consume(String materialCode, int amount) {
        requireValidCode(materialCode);
        var stock = stocks.get(materialCode);
        if (stock == null) {
            stock = new MaterialStock();
        }
        stock.consume(amount);
    }

    private static void requireValidCode(String materialCode) {
        if (materialCode == null || materialCode.isBlank()) {
            throw new IllegalArgumentException("Material code must not be null or blank");
        }
    }
}
