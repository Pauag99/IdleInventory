package com.idleinventory.adapter.in.rest;

import java.util.UUID;

import com.idleinventory.application.port.in.MaterialView;

public record MaterialResponse(UUID adventurerId, String materialCode, int quantity) {

    static MaterialResponse from(MaterialView view) {
        return new MaterialResponse(view.adventurerId(), view.materialCode(), view.quantity());
    }
}
