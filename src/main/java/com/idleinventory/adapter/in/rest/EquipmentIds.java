package com.idleinventory.adapter.in.rest;

import java.util.UUID;
import java.util.regex.Pattern;

final class EquipmentIds {
    private static final Pattern UUID_PATTERN = Pattern.compile("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    private EquipmentIds() {}
    static UUID parse(String value) {
        if (value == null || !UUID_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("Equipment and adventurer identifiers must be UUIDs");
        }
        return UUID.fromString(value);
    }
}
