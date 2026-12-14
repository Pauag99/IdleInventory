package com.idleinventory.adapter.in.rest;

import java.util.List;
import java.util.UUID;

import com.idleinventory.application.port.in.MaterialInventoryView;

public record MaterialInventoryResponse(UUID adventurerId, List<Item> materials) {
    public MaterialInventoryResponse {
        materials = List.copyOf(materials);
    }

    public record Item(String materialCode, int quantity) {
    }

    static MaterialInventoryResponse from(MaterialInventoryView view) {
        return new MaterialInventoryResponse(view.adventurerId(), view.materials().stream()
                .map(item -> new Item(item.materialCode(), item.quantity())).toList());
    }
}
