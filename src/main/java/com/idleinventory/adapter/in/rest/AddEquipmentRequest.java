package com.idleinventory.adapter.in.rest;

import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record AddEquipmentRequest(JsonNode equipmentId, JsonNode equipmentCode) {
    public UUID validatedId() {
        if (equipmentId == null || !equipmentId.isString()) {
            throw new IllegalArgumentException("Equipment identifier must be a UUID string");
        }
        return EquipmentIds.parse(equipmentId.asString());
    }
    public String validatedCode() {
        if (equipmentCode == null || !equipmentCode.isString()) {
            throw new IllegalArgumentException("Equipment code must be a string");
        }
        return equipmentCode.asString();
    }
}
