package com.idleinventory.application.port.in;

import java.util.List;
import java.util.UUID;

public record MaterialInventoryView(UUID adventurerId, List<MaterialInventoryItem> materials) {
    public MaterialInventoryView {
        materials = List.copyOf(materials);
    }
}
