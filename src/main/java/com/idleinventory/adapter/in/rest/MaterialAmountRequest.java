package com.idleinventory.adapter.in.rest;

import tools.jackson.databind.JsonNode;

public record MaterialAmountRequest(JsonNode amount) {

    public int validatedAmount() {
        if (amount == null || !amount.isIntegralNumber() || !amount.canConvertToInt()) {
            throw new IllegalArgumentException("Amount must be an integer within the int range");
        }
        return amount.intValue();
    }
}
