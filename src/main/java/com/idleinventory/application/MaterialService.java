package com.idleinventory.application;

import java.util.Objects;
import java.util.UUID;

import com.idleinventory.application.port.in.AddMaterialUseCase;
import com.idleinventory.application.port.in.ConsumeMaterialUseCase;
import com.idleinventory.application.port.in.GetMaterialUseCase;
import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;

public final class MaterialService implements GetMaterialUseCase, AddMaterialUseCase, ConsumeMaterialUseCase {

    private final AdventurerRepository repository;

    public MaterialService(AdventurerRepository repository) {
        this.repository = Objects.requireNonNull(repository, "Repository must not be null");
    }

    @Override
    public MaterialView getMaterial(UUID adventurerId, String materialCode) {
        return viewOf(find(adventurerId), materialCode);
    }

    @Override
    public MaterialView addMaterial(UUID adventurerId, String materialCode, int amount) {
        var adventurer = find(adventurerId);
        adventurer.addMaterial(materialCode, amount);
        repository.update(adventurer);
        return viewOf(adventurer, materialCode);
    }

    @Override
    public MaterialView consumeMaterial(UUID adventurerId, String materialCode, int amount) {
        var adventurer = find(adventurerId);
        adventurer.consumeMaterial(materialCode, amount);
        repository.update(adventurer);
        return viewOf(adventurer, materialCode);
    }

    private Adventurer find(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        return repository.findById(id).orElseThrow(() -> new AdventurerNotFoundException(id));
    }

    private static MaterialView viewOf(Adventurer adventurer, String code) {
        return new MaterialView(adventurer.id(), code, adventurer.materialQuantity(code));
    }
}
