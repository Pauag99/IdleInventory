package com.idleinventory.domain;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdventurerTest {

    @Test
    void createsAdventurerWithProvidedIdentityAndName() {
        var id = UUID.randomUUID();
        var adventurer = new Adventurer(id, "Ada");

        assertThat(adventurer.id()).isEqualTo(id);
        assertThat(adventurer.name()).isEqualTo("Ada");
        assertThat(adventurer.materialQuantity("ORE")).isZero();
        assertThat(adventurer.materialQuantity("WOOD")).isZero();
    }

    @Test
    void rejectsNullId() {
        assertThatThrownBy(() -> new Adventurer(null, "Ada"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void rejectsInvalidNames(String name) {
        assertThatThrownBy(() -> new Adventurer(UUID.randomUUID(), name))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void managesMaterialsWithoutChangingIdentity() {
        var adventurer = stockedAdventurer();
        var id = adventurer.id();
        adventurer.addMaterial("ORE", 3);
        adventurer.consumeMaterial("ORE", 2);

        assertThat(adventurer.materialQuantity("ORE")).isEqualTo(6);
        assertThat(adventurer.materialQuantity("WOOD")).isEqualTo(7);
        assertThat(adventurer.id()).isEqualTo(id);
        assertThat(adventurer.name()).isEqualTo("Ada");
        adventurer.consumeMaterial("ORE", 6);
        assertThat(adventurer.materialQuantity("ORE")).isZero();
    }

    @Test
    void eachAdventurerOwnsIndependentStock() {
        var first = stockedAdventurer();
        var second = new Adventurer(UUID.randomUUID(), "Ada");
        assertThat(second.materialQuantity("ORE")).isZero();

        second.addMaterial("ORE", 2);
        first.consumeMaterial("ORE", 1);

        assertThat(first.materialQuantity("ORE")).isEqualTo(4);
        assertThat(second.materialQuantity("ORE")).isEqualTo(2);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n"})
    void rejectsInvalidMaterialCodesWithoutChangingStock(String code) {
        var adventurer = stockedAdventurer();

        assertThatThrownBy(() -> adventurer.materialQuantity(code)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adventurer.addMaterial(code, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adventurer.consumeMaterial(code, 1)).isInstanceOf(IllegalArgumentException.class);

        assertOriginalStock(adventurer);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsInvalidAmountsWithoutChangingStock(int amount) {
        var adventurer = stockedAdventurer();

        for (var code : new String[]{"ORE", "STONE"}) {
            assertThatThrownBy(() -> adventurer.addMaterial(code, amount))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> adventurer.consumeMaterial(code, amount))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        assertOriginalStock(adventurer);
        assertThat(adventurer.materialQuantity("STONE")).isZero();
    }

    @Test
    void rejectsInsufficientAndMissingStockWithoutChangingMaterials() {
        var adventurer = stockedAdventurer();

        assertThatThrownBy(() -> adventurer.consumeMaterial("ORE", 6))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> adventurer.consumeMaterial("STONE", 1))
                .isInstanceOf(IllegalStateException.class);

        assertOriginalStock(adventurer);
        assertThat(adventurer.materialQuantity("STONE")).isZero();
    }

    @Test
    void rejectsOverflowWithoutChangingMaterials() {
        var adventurer = new Adventurer(UUID.randomUUID(), "Ada");
        adventurer.addMaterial("ORE", Integer.MAX_VALUE);
        adventurer.addMaterial("WOOD", 7);

        assertThatThrownBy(() -> adventurer.addMaterial("ORE", 1))
                .isInstanceOf(ArithmeticException.class);

        assertThat(adventurer.materialQuantity("ORE")).isEqualTo(Integer.MAX_VALUE);
        assertThat(adventurer.materialQuantity("WOOD")).isEqualTo(7);
    }

    private static Adventurer stockedAdventurer() {
        var adventurer = new Adventurer(UUID.randomUUID(), "Ada");
        adventurer.addMaterial("ORE", 5);
        adventurer.addMaterial("WOOD", 7);
        return adventurer;
    }

    private static void assertOriginalStock(Adventurer adventurer) {
        assertThat(adventurer.materialQuantity("ORE")).isEqualTo(5);
        assertThat(adventurer.materialQuantity("WOOD")).isEqualTo(7);
    }
}
