package com.idleinventory.adapter.in.rest;

import java.util.UUID;
import com.idleinventory.application.port.in.EquipmentView;

public record EquipmentResponse(UUID adventurerId, UUID equipmentId, String equipmentCode, boolean locked) {
    static EquipmentResponse from(EquipmentView view) {
        return new EquipmentResponse(view.adventurerId(), view.equipmentId(), view.equipmentCode(), view.locked());
    }
}
