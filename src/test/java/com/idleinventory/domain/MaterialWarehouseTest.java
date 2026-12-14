package com.idleinventory.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MaterialWarehouseTest {

    @Test
    void inventoryStartsEmpty() {
        assertThat(new MaterialWarehouse().inventory()).isEmpty();
    }

    @Test
    void inventoryAccumulatesOrdersExactCodesAndOmitsZeroStock() {
        var warehouse = new MaterialWarehouse();
        warehouse.add("ore", 2);
        warehouse.add("WOOD", 3);
        warehouse.add("ORE", 5);
        warehouse.add("ORE", 2);
        warehouse.add(" ORE ", 1);
        warehouse.add("STONE", 4);
        warehouse.consume("STONE", 4);

        var inventory = warehouse.inventory();

        assertThat(inventory.keySet()).containsExactly(" ORE ", "ORE", "WOOD", "ore");
        assertThat(inventory).containsEntry("ORE", 7).containsEntry("WOOD", 3).containsEntry("ore", 2);
        assertThat(warehouse.quantity("ORE")).isEqualTo(7);
        assertThat(warehouse.quantity("STONE")).isZero();
    }

    @Test
    void inventoryIsAnImmutableIndependentSnapshot() {
        var warehouse = new MaterialWarehouse();
        warehouse.add("ORE", 5);
        var inventory = warehouse.inventory();

        assertThatThrownBy(() -> inventory.put("ORE", 100)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> inventory.entrySet().iterator().next().setValue(100))
                .isInstanceOf(UnsupportedOperationException.class);
        warehouse.consume("ORE", 5);
        warehouse.add("WOOD", 2);

        assertThat(inventory).containsOnlyKeys("ORE").containsEntry("ORE", 5);
        assertThat(warehouse.inventory()).containsOnlyKeys("WOOD").containsEntry("WOOD", 2);
    }

    @Test
    void newWarehouseHasNoStock() {
        var warehouse = new MaterialWarehouse();

        assertThat(warehouse.quantity("ORE")).isZero();
        assertThat(warehouse.quantity("WOOD")).isZero();
    }

    @Test
    void accumulatesStockIndependentlyByMaterial() {
        var warehouse = new MaterialWarehouse();
        warehouse.add("ORE", 5);
        assertThat(warehouse.quantity("ORE")).isEqualTo(5);

        warehouse.add("WOOD", 7);
        warehouse.add("ORE", 3);

        assertThat(warehouse.quantity("ORE")).isEqualTo(8);
        assertThat(warehouse.quantity("WOOD")).isEqualTo(7);
        assertThat(warehouse.quantity("STONE")).isZero();
    }

    @Test
    void consumptionOnlyChangesSelectedMaterial() {
        var warehouse = stockedWarehouse();

        warehouse.consume("ORE", 3);

        assertThat(warehouse.quantity("ORE")).isEqualTo(2);
        assertThat(warehouse.quantity("WOOD")).isEqualTo(7);
    }

    @Test
    void canConsumeAllStockAndAddAgain() {
        var warehouse = stockedWarehouse();
        warehouse.consume("ORE", 5);
        assertThat(warehouse.quantity("ORE")).isZero();

        warehouse.add("ORE", 2);

        assertThat(warehouse.quantity("ORE")).isEqualTo(2);
    }

    @Test
    void rejectsInsufficientStockWithoutChangingWarehouse() {
        var warehouse = stockedWarehouse();

        assertThatThrownBy(() -> warehouse.consume("ORE", 6))
                .isInstanceOf(IllegalStateException.class);

        assertOriginalStock(warehouse);
    }

    @Test
    void rejectsConsumptionOfUnknownMaterialWithoutChangingWarehouse() {
        var warehouse = stockedWarehouse();

        assertThatThrownBy(() -> warehouse.consume("STONE", 1))
                .isInstanceOf(IllegalStateException.class);

        assertThat(warehouse.quantity("STONE")).isZero();
        assertOriginalStock(warehouse);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void rejectsInvalidCodesForEveryOperation(String code) {
        var warehouse = stockedWarehouse();

        assertThatThrownBy(() -> warehouse.quantity(code)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> warehouse.add(code, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> warehouse.consume(code, 1)).isInstanceOf(IllegalArgumentException.class);

        assertOriginalStock(warehouse);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsInvalidAmountsForExistingAndUnknownMaterials(int amount) {
        var warehouse = stockedWarehouse();

        for (var code : new String[]{"ORE", "STONE"}) {
            assertThatThrownBy(() -> warehouse.add(code, amount))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> warehouse.consume(code, amount))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        assertThat(warehouse.quantity("STONE")).isZero();
        assertOriginalStock(warehouse);
    }

    @Test
    void rejectsOverflowWithoutChangingAnyMaterial() {
        var warehouse = new MaterialWarehouse();
        warehouse.add("ORE", Integer.MAX_VALUE);
        warehouse.add("WOOD", 7);

        assertThatThrownBy(() -> warehouse.add("ORE", 1)).isInstanceOf(ArithmeticException.class);

        assertThat(warehouse.quantity("ORE")).isEqualTo(Integer.MAX_VALUE);
        assertThat(warehouse.quantity("WOOD")).isEqualTo(7);
    }

    @Test
    void warehousesDoNotShareStock() {
        var first = stockedWarehouse();
        var second = new MaterialWarehouse();
        second.add("ORE", 2);

        assertThat(first.quantity("ORE")).isEqualTo(5);
        assertThat(second.quantity("ORE")).isEqualTo(2);
    }

    private static MaterialWarehouse stockedWarehouse() {
        var warehouse = new MaterialWarehouse();
        warehouse.add("ORE", 5);
        warehouse.add("WOOD", 7);
        return warehouse;
    }

    private static void assertOriginalStock(MaterialWarehouse warehouse) {
        assertThat(warehouse.quantity("ORE")).isEqualTo(5);
        assertThat(warehouse.quantity("WOOD")).isEqualTo(7);
    }
}
