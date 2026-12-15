package com.idleinventory.application.port.in;

import java.util.UUID;

public record EquipmentView(UUID adventurerId, UUID equipmentId, String equipmentCode, boolean locked) {}
