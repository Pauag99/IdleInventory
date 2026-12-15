package com.idleinventory.application;

import java.util.Objects;
import java.util.UUID;

import com.idleinventory.application.port.in.AddMaterialUseCase;
import com.idleinventory.application.port.in.ConsumeMaterialUseCase;
import com.idleinventory.application.port.in.GetMaterialUseCase;
import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.in.GetMaterialInventoryUseCase;
import com.idleinventory.application.port.in.MaterialInventoryView;
import com.idleinventory.application.port.in.MaterialInventoryItem;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.domain.Adventurer;

public final class MaterialService implements GetMaterialUseCase, AddMaterialUseCase, ConsumeMaterialUseCase,
        GetMaterialInventoryUseCase {

    private final AdventurerRepository repository;

    public MaterialService(AdventurerRepository repository) {
        this.repository = Objects.requireNonNull(repository, "Repository must not be null");
    }

    @Override
    public MaterialInventoryView getInventory(UUID adventurerId) {
        var adventurer = find(adventurerId);
        var materials = adventurer.materialInventory().entrySet().stream()
                .map(entry -> new MaterialInventoryItem(entry.getKey(), entry.getValue()))
                .toList();
        return new MaterialInventoryView(adventurer.id(), materials);
    }

    @Override
    public MaterialView getMaterial(UUID adventurerId, String materialCode) {
        return viewOf(find(adventurerId), materialCode);
    }

    @Override
    public MaterialView addMaterial(UUID adventurerId, String materialCode, int amount) {
        var stored = findForUpdate(adventurerId);
        stored.adventurer().addMaterial(materialCode, amount);
        repository.update(stored.adventurer(), stored.version());
        return viewOf(stored.adventurer(), materialCode);
    }

    @Override
    public MaterialView consumeMaterial(UUID adventurerId, String materialCode, int amount) {
        var stored = findForUpdate(adventurerId);
        stored.adventurer().consumeMaterial(materialCode, amount);
        repository.update(stored.adventurer(), stored.version());
        return viewOf(stored.adventurer(), materialCode);
    }

    private VersionedAdventurer findForUpdate(UUID id) {
        if (id == null) throw new IllegalArgumentException("Adventurer id must not be null");
        return repository.findVersionedById(id).orElseThrow(() -> new AdventurerNotFoundException(id));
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
