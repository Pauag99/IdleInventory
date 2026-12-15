package com.idleinventory.adapter.in.rest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StorageModeController {
    private final boolean persistent;

    public StorageModeController(@Value("${idleinventory.storage.persistent:false}") boolean persistent) {
        this.persistent = persistent;
    }

    @GetMapping("/api/config")
    public StorageModeResponse get() {
        return new StorageModeResponse(persistent);
    }

    public record StorageModeResponse(boolean persistent) {
    }
}
