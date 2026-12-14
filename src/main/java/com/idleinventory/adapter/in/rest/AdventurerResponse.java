package com.idleinventory.adapter.in.rest;

import java.util.UUID;

import com.idleinventory.application.port.in.AdventurerView;

public record AdventurerResponse(UUID id, String name) {

    static AdventurerResponse from(AdventurerView view) {
        return new AdventurerResponse(view.id(), view.name());
    }
}
