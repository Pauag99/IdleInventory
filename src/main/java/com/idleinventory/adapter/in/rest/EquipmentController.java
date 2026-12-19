package com.idleinventory.adapter.in.rest;

import java.net.URI;
import com.idleinventory.application.port.in.AddEquipmentUseCase;
import com.idleinventory.application.port.in.GetEquipmentUseCase;
import com.idleinventory.application.port.in.GetEquipmentInventoryUseCase;
import com.idleinventory.application.port.in.LockEquipmentUseCase;
import com.idleinventory.application.port.in.UnlockEquipmentUseCase;
import com.idleinventory.application.port.in.RemoveEquipmentUseCase;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/api/adventurers/{adventurerId}/equipment", produces = MediaType.APPLICATION_JSON_VALUE)
public class EquipmentController {
    private final AddEquipmentUseCase add;
    private final GetEquipmentUseCase get;
    private final GetEquipmentInventoryUseCase list;
    private final LockEquipmentUseCase lock;
    private final UnlockEquipmentUseCase unlock;
    private final RemoveEquipmentUseCase remove;

    public EquipmentController(AddEquipmentUseCase add, GetEquipmentUseCase get, GetEquipmentInventoryUseCase list,
            LockEquipmentUseCase lock, UnlockEquipmentUseCase unlock, RemoveEquipmentUseCase remove) {
        this.add = add; this.get = get; this.list = list;
        this.lock = lock; this.unlock = unlock; this.remove = remove;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<EquipmentResponse> add(@PathVariable String adventurerId, @RequestBody AddEquipmentRequest request) {
        var response = EquipmentResponse.from(add.addEquipment(EquipmentIds.parse(adventurerId),
                request.equipmentId(), request.equipmentCode(), request.type()));
        return ResponseEntity.created(URI.create("/api/adventurers/" + response.adventurerId() + "/equipment/" + response.equipmentId())).body(response);
    }

    @GetMapping
    public EquipmentInventoryResponse list(@PathVariable String adventurerId) {
        return EquipmentInventoryResponse.from(list.getEquipmentInventory(EquipmentIds.parse(adventurerId)));
    }

    @GetMapping("/{equipmentId}")
    public EquipmentResponse get(@PathVariable String adventurerId, @PathVariable String equipmentId) {
        return EquipmentResponse.from(get.getEquipment(EquipmentIds.parse(adventurerId), EquipmentIds.parse(equipmentId)));
    }

    @PutMapping("/{equipmentId}/lock")
    public EquipmentResponse lock(@PathVariable String adventurerId, @PathVariable String equipmentId) {
        return EquipmentResponse.from(lock.lockEquipment(EquipmentIds.parse(adventurerId), EquipmentIds.parse(equipmentId)));
    }

    @DeleteMapping("/{equipmentId}/lock")
    public EquipmentResponse unlock(@PathVariable String adventurerId, @PathVariable String equipmentId) {
        return EquipmentResponse.from(unlock.unlockEquipment(EquipmentIds.parse(adventurerId), EquipmentIds.parse(equipmentId)));
    }

    @DeleteMapping("/{equipmentId}")
    public ResponseEntity<Void> remove(@PathVariable String adventurerId, @PathVariable String equipmentId) {
        remove.removeEquipment(EquipmentIds.parse(adventurerId), EquipmentIds.parse(equipmentId));
        return ResponseEntity.noContent().build();
    }
}
