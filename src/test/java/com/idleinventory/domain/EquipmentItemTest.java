package com.idleinventory.domain;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EquipmentItemTest {

    @Test
    void createsUnlockedItemWithProvidedIdentityAndCode() {
        var id = UUID.randomUUID();
        var item = new EquipmentItem(id, "SWORD");

        assertThat(item.id()).isEqualTo(id);
        assertThat(item.equipmentCode()).isEqualTo("SWORD");
        assertThat(item.isLocked()).isFalse();
    }

    @Test
    void rejectsNullId() {
        assertThatThrownBy(() -> new EquipmentItem(null, "SWORD"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n", "\u2003", "\u001c", "\u3000"})
    void rejectsNullEmptyAndBlankCodes(String code) {
        assertThatThrownBy(() -> new EquipmentItem(UUID.randomUUID(), code))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SWORD", "sword", " SWORD ", "\tSWORD\n"})
    void preservesExactCodeThroughRepeatedLockTransitions(String code) {
        var id = UUID.randomUUID();
        var item = new EquipmentItem(id, code);

        item.unlock();
        assertThat(item.isLocked()).isFalse();
        assertIdentity(item, id, code);
        item.lock();
        item.lock();
        assertThat(item.isLocked()).isTrue();
        assertIdentity(item, id, code);
        item.unlock();
        item.unlock();
        assertThat(item.isLocked()).isFalse();
        assertIdentity(item, id, code);
        item.lock();
        assertThat(item.isLocked()).isTrue();
        assertIdentity(item, id, code);
    }

    @Test
    void itemsOfSameTypeHaveIndependentIdentityAndLockState() {
        var firstId = UUID.randomUUID();
        var secondId = UUID.randomUUID();
        var first = new EquipmentItem(firstId, "SWORD");
        var second = new EquipmentItem(secondId, "SWORD");

        first.lock();

        assertThat(first.id()).isEqualTo(firstId).isNotEqualTo(second.id());
        assertThat(second.id()).isEqualTo(secondId);
        assertThat(first.equipmentCode()).isEqualTo(second.equipmentCode());
        assertThat(first.isLocked()).isTrue();
        assertThat(second.isLocked()).isFalse();
    }

    private static void assertIdentity(EquipmentItem item, UUID id, String code) {
        assertThat(item.id()).isEqualTo(id);
        assertThat(item.equipmentCode()).isEqualTo(code);
    }
}
