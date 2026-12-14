package com.idleinventory.application.port.in;

import java.util.UUID;

public interface GetMaterialUseCase {
    MaterialView getMaterial(UUID adventurerId, String materialCode);
}
