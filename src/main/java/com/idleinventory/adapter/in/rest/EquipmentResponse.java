package com.idleinventory.adapter.in.rest;

import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.idleinventory.application.port.in.EquipmentView;
import com.idleinventory.domain.EquipmentType;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EquipmentResponse(UUID adventurerId, UUID equipmentId, String equipmentCode, boolean locked,
                                String type, String weaponType, String grip) {
    static EquipmentResponse from(EquipmentView view) {
        return from(view.adventurerId(), view);
    }

    static EquipmentResponse inSlot(EquipmentView view) {
        return from(null, view);
    }

    private static EquipmentResponse from(UUID owner, EquipmentView view) {
        return switch (view.type()) {
            case EquipmentType.Gear gear -> new EquipmentResponse(owner, view.equipmentId(), view.equipmentCode(),
                    view.locked(), gear.name(), null, null);
            case EquipmentType.Weapon weapon -> new EquipmentResponse(owner, view.equipmentId(), view.equipmentCode(),
                    view.locked(), "WEAPON", weapon.type().name(), weapon.grip().name());
        };
    }
}
