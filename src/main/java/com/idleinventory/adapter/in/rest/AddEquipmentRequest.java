package com.idleinventory.adapter.in.rest;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.idleinventory.domain.EquipmentType;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record AddEquipmentRequest(UUID equipmentId, String equipmentCode, EquipmentType type) {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    static AddEquipmentRequest parse(JsonNode body) {
        return new AddEquipmentRequest(EquipmentIds.fromBody(body.get("equipmentId")),
                requiredString(body, "equipmentCode"), classification(body));
    }

    private static EquipmentType classification(JsonNode body) {
        String type = body.has("type") ? requiredString(body, "type") : "UNCLASSIFIED";
        if ("WEAPON".equals(type)) {
            return new EquipmentType.Weapon(EquipmentType.WeaponType.valueOf(requiredString(body, "weaponType")),
                    EquipmentType.Grip.valueOf(requiredString(body, "grip")));
        }
        if (body.has("weaponType") || body.has("grip")) {
            throw new IllegalArgumentException("Only weapons have a weapon type and grip");
        }
        return EquipmentType.Gear.valueOf(type);
    }

    private static String requiredString(JsonNode body, String field) {
        var value = body.get(field);
        if (value == null || !value.isString()) throw new IllegalArgumentException(field + " must be a string");
        return value.asString();
    }
}
