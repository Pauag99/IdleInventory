package com.idleinventory.application;

import java.util.Objects;
import java.util.UUID;

import com.idleinventory.application.port.in.AdventurerView;
import com.idleinventory.application.port.in.CreateAdventurerUseCase;
import com.idleinventory.application.port.in.GetAdventurerUseCase;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;

public final class AdventurerService implements CreateAdventurerUseCase, GetAdventurerUseCase {

    private final AdventurerRepository repository;

    public AdventurerService(AdventurerRepository repository) {
        this.repository = Objects.requireNonNull(repository, "Repository must not be null");
    }

    @Override
    public AdventurerView create(UUID id, String name) {
        var adventurer = new Adventurer(id, name);
        repository.register(adventurer);
        return viewOf(adventurer);
    }

    @Override
    public AdventurerView get(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        return repository.findById(id)
                .map(AdventurerService::viewOf)
                .orElseThrow(() -> new AdventurerNotFoundException(id));
    }

    private static AdventurerView viewOf(Adventurer adventurer) {
        return new AdventurerView(adventurer.id(), adventurer.name());
    }
}
