package com.idleinventory.application.port.in;

import java.util.UUID;

public record MaterialView(UUID adventurerId, String materialCode, int quantity) {
}
