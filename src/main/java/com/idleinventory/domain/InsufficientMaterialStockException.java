package com.idleinventory.domain;

public final class InsufficientMaterialStockException extends IllegalStateException {
    public InsufficientMaterialStockException() {
        super("Insufficient material stock");
    }
}
