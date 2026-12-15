package com.idleinventory.adapter.in.rest;

import java.util.UUID;

import com.idleinventory.application.port.in.AddMaterialUseCase;
import com.idleinventory.application.port.in.ConsumeMaterialUseCase;
import com.idleinventory.application.port.in.GetMaterialUseCase;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/api/adventurers/{id}/materials/{code}", produces = MediaType.APPLICATION_JSON_VALUE)
public class MaterialController {

    private final GetMaterialUseCase getMaterial;
    private final AddMaterialUseCase addMaterial;
    private final ConsumeMaterialUseCase consumeMaterial;

    public MaterialController(GetMaterialUseCase getMaterial, AddMaterialUseCase addMaterial,
            ConsumeMaterialUseCase consumeMaterial) {
        this.getMaterial = getMaterial;
        this.addMaterial = addMaterial;
        this.consumeMaterial = consumeMaterial;
    }

    @GetMapping
    public MaterialResponse get(@PathVariable UUID id, @PathVariable String code) {
        return MaterialResponse.from(getMaterial.getMaterial(id, code));
    }

    @PostMapping(path = "/entries", consumes = MediaType.APPLICATION_JSON_VALUE)
    public MaterialResponse add(@PathVariable UUID id, @PathVariable String code,
            @RequestHeader("Idempotency-Key") String key, @RequestBody MaterialAmountRequest request) {
        return MaterialResponse.from(addMaterial.addMaterial(id, code, request.validatedAmount(), parseKey(key)));
    }

    @PostMapping(path = "/consumptions", consumes = MediaType.APPLICATION_JSON_VALUE)
    public MaterialResponse consume(@PathVariable UUID id, @PathVariable String code,
            @RequestHeader("Idempotency-Key") String key, @RequestBody MaterialAmountRequest request) {
        return MaterialResponse.from(consumeMaterial.consumeMaterial(id, code, request.validatedAmount(), parseKey(key)));
    }

    private static UUID parseKey(String key) {
        if (!key.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new IllegalArgumentException("Idempotency-Key must be a UUID");
        }
        return UUID.fromString(key);
    }
}
