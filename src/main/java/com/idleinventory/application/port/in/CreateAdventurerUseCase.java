package com.idleinventory.application.port.in;

import java.util.UUID;

public interface CreateAdventurerUseCase {
    AdventurerView create(UUID id, String name);
}
