package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.util.UUID;

import com.idleinventory.application.port.in.CreateAdventurerUseCase;
import com.idleinventory.application.port.in.GetAdventurerUseCase;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/api/adventurers", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdventurerController {

    private final CreateAdventurerUseCase createAdventurer;
    private final GetAdventurerUseCase getAdventurer;

    public AdventurerController(CreateAdventurerUseCase createAdventurer, GetAdventurerUseCase getAdventurer) {
        this.createAdventurer = createAdventurer;
        this.getAdventurer = getAdventurer;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AdventurerResponse> create(@RequestBody CreateAdventurerRequest request) {
        var response = AdventurerResponse.from(createAdventurer.create(request.id(), request.name()));
        return ResponseEntity.created(URI.create("/api/adventurers/" + response.id())).body(response);
    }

    @GetMapping("/{id}")
    public AdventurerResponse get(@PathVariable UUID id) {
        return AdventurerResponse.from(getAdventurer.get(id));
    }
}
