package com.idleinventory.application.port.in;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.idleinventory.domain.EquipmentSlot;

public record ActiveEquipmentView(UUID adventurerId, Map<EquipmentSlot, Optional<EquipmentView>> slots) {
    public ActiveEquipmentView {
        slots = Map.copyOf(slots);
        if (slots.size() != EquipmentSlot.values().length) {
            throw new IllegalArgumentException("All equipment slots are required");
        }
    }
}
