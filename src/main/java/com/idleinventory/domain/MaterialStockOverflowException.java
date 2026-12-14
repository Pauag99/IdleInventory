package com.idleinventory.domain;

public final class MaterialStockOverflowException extends ArithmeticException {
    public MaterialStockOverflowException() {
        super("Material stock exceeds the maximum quantity");
    }
}
