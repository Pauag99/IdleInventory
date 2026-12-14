package com.idleinventory.adapter.in.rest;

import java.util.UUID;

import com.idleinventory.application.port.in.GetMaterialInventoryUseCase;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MaterialInventoryController {
    private final GetMaterialInventoryUseCase getInventory;

    public MaterialInventoryController(GetMaterialInventoryUseCase getInventory) {
        this.getInventory = getInventory;
    }

    @GetMapping(path = "/api/adventurers/{id}/materials", produces = MediaType.APPLICATION_JSON_VALUE)
    public MaterialInventoryResponse get(@PathVariable UUID id) {
        return MaterialInventoryResponse.from(getInventory.getInventory(id));
    }
}
