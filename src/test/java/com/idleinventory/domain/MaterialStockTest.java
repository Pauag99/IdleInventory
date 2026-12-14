package com.idleinventory.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MaterialStockTest {

    @Test
    void startsWithZeroQuantity() {
        var stock = new MaterialStock();

        assertThat(stock.quantity()).isZero();
    }

    @Test
    void addsMaterials() {
        var stock = new MaterialStock();

        stock.add(5);

        assertThat(stock.quantity()).isEqualTo(5);
    }

    @Test
    void accumulatesSuccessiveAdditions() {
        var stock = new MaterialStock();
        stock.add(5);

        stock.add(3);

        assertThat(stock.quantity()).isEqualTo(8);
    }

    @Test
    void consumesAvailableMaterials() {
        var stock = new MaterialStock();
        stock.add(5);

        stock.consume(3);

        assertThat(stock.quantity()).isEqualTo(2);
    }

    @Test
    void canConsumeAllMaterials() {
        var stock = new MaterialStock();
        stock.add(5);

        stock.consume(5);

        assertThat(stock.quantity()).isZero();
    }

    @Test
    void rejectsConsumptionAboveAvailableStockWithoutChangingQuantity() {
        var stock = new MaterialStock();
        stock.add(5);

        assertThatThrownBy(() -> stock.consume(6))
                .isInstanceOf(IllegalStateException.class);

        assertThat(stock.quantity()).isEqualTo(5);
    }

    @Test
    void rejectsConsumptionFromEmptyStock() {
        var stock = new MaterialStock();

        assertThatThrownBy(() -> stock.consume(1))
                .isInstanceOf(IllegalStateException.class);

        assertThat(stock.quantity()).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveAdditionsWithoutChangingQuantity(int amount) {
        var stock = new MaterialStock();
        stock.add(5);

        assertThatThrownBy(() -> stock.add(amount))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(stock.quantity()).isEqualTo(5);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveConsumptionWithoutChangingQuantity(int amount) {
        var stock = new MaterialStock();
        stock.add(5);

        assertThatThrownBy(() -> stock.consume(amount))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(stock.quantity()).isEqualTo(5);
    }

    @Test
    void supportsMaximumQuantity() {
        var stock = new MaterialStock();

        stock.add(Integer.MAX_VALUE);

        assertThat(stock.quantity()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void rejectsOverflowWithoutChangingQuantity() {
        var stock = new MaterialStock();
        stock.add(Integer.MAX_VALUE);

        assertThatThrownBy(() -> stock.add(1))
                .isInstanceOf(ArithmeticException.class);

        assertThat(stock.quantity()).isEqualTo(Integer.MAX_VALUE);
    }
}
