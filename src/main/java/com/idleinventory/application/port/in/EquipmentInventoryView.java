package com.idleinventory.application.port.in;

import java.util.List;
import java.util.UUID;

public record EquipmentInventoryView(UUID adventurerId, List<EquipmentView> equipment) {
    public EquipmentInventoryView {
        equipment = List.copyOf(equipment);
    }
}
