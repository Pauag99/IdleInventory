package com.idleinventory.domain;

public final class MaterialStock {

    private int quantity = 0;

    public int quantity() {
        return quantity;
    }

    public void add(int amount) {
        requirePositive(amount);
        try {
            quantity = Math.addExact(quantity, amount);
        } catch (ArithmeticException exception) {
            throw new MaterialStockOverflowException();
        }
    }

    public void consume(int amount) {
        requirePositive(amount);
        if (amount > quantity) {
            throw new InsufficientMaterialStockException();
        }
        quantity -= amount;
    }

    private static void requirePositive(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }
}
