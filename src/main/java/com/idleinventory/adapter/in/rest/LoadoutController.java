package com.idleinventory.adapter.in.rest;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

import com.idleinventory.application.port.in.EquipItemUseCase;
import com.idleinventory.application.port.in.GetActiveEquipmentUseCase;
import com.idleinventory.application.port.in.UnequipItemUseCase;
import com.idleinventory.domain.EquipmentSlot;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping(path = "/api/adventurers/{adventurerId}/loadout", produces = MediaType.APPLICATION_JSON_VALUE)
public class LoadoutController {
    private final GetActiveEquipmentUseCase get;
    private final EquipItemUseCase equip;
    private final UnequipItemUseCase unequip;

    public LoadoutController(GetActiveEquipmentUseCase get, EquipItemUseCase equip, UnequipItemUseCase unequip) {
        this.get = get;
        this.equip = equip;
        this.unequip = unequip;
    }

    public record LoadoutResponse(UUID adventurerId, Map<EquipmentSlot, EquipmentResponse> slots) {}
    public record EquipRequest(JsonNode equipmentId) {}

    @GetMapping
    public LoadoutResponse get(@PathVariable String adventurerId) {
        var active = get.getActiveEquipment(EquipmentIds.parse(adventurerId));
        var slots = new EnumMap<EquipmentSlot, EquipmentResponse>(EquipmentSlot.class);
        active.slots().forEach((slot, item) -> slots.put(slot, item.map(EquipmentResponse::inSlot).orElse(null)));
        return new LoadoutResponse(active.adventurerId(), slots);
    }

    @PutMapping(path = "/{slot}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void equip(@PathVariable String adventurerId, @PathVariable String slot, @RequestBody EquipRequest request) {
        equip.equipItem(EquipmentIds.parse(adventurerId), EquipmentIds.fromBody(request.equipmentId()),
                EquipmentSlot.valueOf(slot));
    }

    @DeleteMapping("/{slot}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unequip(@PathVariable String adventurerId, @PathVariable String slot) {
        unequip.unequipItem(EquipmentIds.parse(adventurerId), EquipmentSlot.valueOf(slot));
    }
}
