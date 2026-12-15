package com.idleinventory.adapter.in.rest;

import java.util.List;
import java.util.UUID;
import com.idleinventory.application.port.in.EquipmentInventoryView;

public record EquipmentInventoryResponse(UUID adventurerId, List<EquipmentResponse> equipment) {
    public EquipmentInventoryResponse {
        equipment = List.copyOf(equipment);
    }
    static EquipmentInventoryResponse from(EquipmentInventoryView view) {
        return new EquipmentInventoryResponse(view.adventurerId(), view.equipment().stream().map(EquipmentResponse::from).toList());
    }
}
