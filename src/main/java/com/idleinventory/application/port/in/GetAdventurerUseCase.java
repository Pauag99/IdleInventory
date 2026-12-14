package com.idleinventory.application.port.in;

import java.util.UUID;

public interface GetAdventurerUseCase {
    AdventurerView get(UUID id);
}
