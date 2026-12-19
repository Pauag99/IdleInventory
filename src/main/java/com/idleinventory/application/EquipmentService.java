package com.idleinventory.application;

import java.util.EnumMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.port.in.ActiveEquipmentView;
import com.idleinventory.application.port.in.AddEquipmentUseCase;
import com.idleinventory.application.port.in.EquipItemUseCase;
import com.idleinventory.application.port.in.GetActiveEquipmentUseCase;
import com.idleinventory.application.port.in.UnequipItemUseCase;
import com.idleinventory.application.port.in.GetEquipmentUseCase;
import com.idleinventory.application.port.in.GetEquipmentInventoryUseCase;
import com.idleinventory.application.port.in.LockEquipmentUseCase;
import com.idleinventory.application.port.in.UnlockEquipmentUseCase;
import com.idleinventory.application.port.in.RemoveEquipmentUseCase;
import com.idleinventory.application.port.in.EquipmentView;
import com.idleinventory.application.port.in.EquipmentInventoryView;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.domain.EquipmentItem;
import com.idleinventory.domain.EquipmentSlot;
import com.idleinventory.domain.EquipmentType;

public final class EquipmentService implements AddEquipmentUseCase, GetEquipmentUseCase,
        EquipItemUseCase, UnequipItemUseCase, GetActiveEquipmentUseCase,
        GetEquipmentInventoryUseCase, LockEquipmentUseCase, UnlockEquipmentUseCase, RemoveEquipmentUseCase {

    private final AdventurerRepository repository;

    public EquipmentService(AdventurerRepository repository) {
        this.repository = Objects.requireNonNull(repository, "Repository must not be null");
    }

    @Override
    public EquipmentView addEquipment(UUID adventurerId, UUID equipmentId, String equipmentCode, EquipmentType type) {
        requireId(adventurerId);
        var item = new EquipmentItem(equipmentId, equipmentCode, type);
        var stored = findForUpdate(adventurerId);
        stored.adventurer().addEquipment(item);
        repository.update(stored.adventurer(), stored.version());
        return viewOf(adventurerId, item);
    }

    @Override
    public ActiveEquipmentView getActiveEquipment(UUID adventurerId) {
        requireId(adventurerId);
        var adventurer = repository.findById(adventurerId).orElseThrow(() -> new AdventurerNotFoundException(adventurerId));
        var slots = new EnumMap<EquipmentSlot, Optional<EquipmentView>>(EquipmentSlot.class);
        for (var slot : EquipmentSlot.values()) {
            slots.put(slot, adventurer.equippedAt(slot).map(item -> viewOf(adventurerId, item)));
        }
        return new ActiveEquipmentView(adventurerId, slots);
    }

    @Override
    public void equipItem(UUID adventurerId, UUID equipmentId, EquipmentSlot slot) {
        requireId(adventurerId);
        requireId(equipmentId);
        var stored = findForUpdate(adventurerId);
        stored.adventurer().equip(equipmentId, slot);
        repository.update(stored.adventurer(), stored.version());
    }

    @Override
    public void unequipItem(UUID adventurerId, EquipmentSlot slot) {
        requireId(adventurerId);
        var stored = findForUpdate(adventurerId);
        if (stored.adventurer().equippedAt(slot).isEmpty()) return;
        stored.adventurer().unequip(slot);
        repository.update(stored.adventurer(), stored.version());
    }

    @Override
    public EquipmentView getEquipment(UUID adventurerId, UUID equipmentId) {
        requireId(adventurerId);
        requireId(equipmentId);
        var adventurer = repository.findById(adventurerId).orElseThrow(() -> new AdventurerNotFoundException(adventurerId));
        return viewOf(adventurerId, adventurer.getEquipment(equipmentId));
    }

    @Override
    public EquipmentInventoryView getEquipmentInventory(UUID adventurerId) {
        requireId(adventurerId);
        var adventurer = repository.findById(adventurerId).orElseThrow(() -> new AdventurerNotFoundException(adventurerId));
        var equipment = adventurer.equipmentInventory().values().stream()
                .map(item -> viewOf(adventurerId, item)).toList();
        return new EquipmentInventoryView(adventurerId, equipment);
    }

    @Override
    public EquipmentView lockEquipment(UUID adventurerId, UUID equipmentId) {
        return setLocked(adventurerId, equipmentId, true);
    }

    @Override
    public EquipmentView unlockEquipment(UUID adventurerId, UUID equipmentId) {
        return setLocked(adventurerId, equipmentId, false);
    }

    @Override
    public void removeEquipment(UUID adventurerId, UUID equipmentId) {
        requireId(adventurerId);
        requireId(equipmentId);
        var stored = findForUpdate(adventurerId);
        stored.adventurer().removeEquipment(equipmentId);
        repository.update(stored.adventurer(), stored.version());
    }

    private EquipmentView setLocked(UUID adventurerId, UUID equipmentId, boolean locked) {
        requireId(adventurerId);
        requireId(equipmentId);
        var stored = findForUpdate(adventurerId);
        var item = stored.adventurer().getEquipment(equipmentId);
        if (item.isLocked() != locked) {
            if (locked) stored.adventurer().lockEquipment(equipmentId);
            else stored.adventurer().unlockEquipment(equipmentId);
            repository.update(stored.adventurer(), stored.version());
        }
        return viewOf(adventurerId, stored.adventurer().getEquipment(equipmentId));
    }

    private VersionedAdventurer findForUpdate(UUID adventurerId) {
        return repository.findVersionedById(adventurerId).orElseThrow(() -> new AdventurerNotFoundException(adventurerId));
    }

    private static EquipmentView viewOf(UUID adventurerId, EquipmentItem item) {
        return new EquipmentView(adventurerId, item.id(), item.equipmentCode(), item.isLocked(), item.type());
    }

    private static void requireId(UUID id) {
        if (id == null) throw new IllegalArgumentException("Adventurer and equipment ids must not be null");
    }
}
