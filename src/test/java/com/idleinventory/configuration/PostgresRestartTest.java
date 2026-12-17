package com.idleinventory.configuration;

import java.util.UUID;

import com.idleinventory.IdleInventoryApplication;
import com.idleinventory.domain.EquipmentItem;
import com.idleinventory.domain.EquipmentSlot;
import com.idleinventory.domain.EquipmentType;
import com.idleinventory.application.port.in.AddMaterialUseCase;
import com.idleinventory.application.port.in.ConsumeMaterialUseCase;
import com.idleinventory.application.port.in.CreateAdventurerUseCase;
import com.idleinventory.application.port.in.GetAdventurerUseCase;
import com.idleinventory.application.port.in.GetMaterialUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
class PostgresRestartTest {

    @Test
    void dataSurvivesClosingAndRecreatingApplicationContext() {
        var id = UUID.randomUUID();
        var entryKey = UUID.randomUUID();
        var consumptionKey = UUID.randomUUID();
        var sword = new EquipmentType.Weapon(EquipmentType.WeaponType.SWORD, EquipmentType.Grip.TWO_HANDED);
        try (var first = new SpringApplicationBuilder(IdleInventoryApplication.class)
                .profiles("postgres").web(WebApplicationType.NONE).run()) {
            first.getBean(CreateAdventurerUseCase.class).create(id, "Restart test");
            var repository = first.getBean(com.idleinventory.application.port.out.AdventurerRepository.class);
            var loaded = repository.findVersionedById(id).orElseThrow();
            loaded.adventurer().addEquipment(new EquipmentItem(id, " SWORD ", sword));
            loaded.adventurer().equip(id, EquipmentSlot.MAIN_HAND);
            loaded.adventurer().lockEquipment(id);
            repository.update(loaded.adventurer(), loaded.version());
            first.getBean(AddMaterialUseCase.class).addMaterial(id, "ORE", 5, entryKey);
            first.getBean(ConsumeMaterialUseCase.class).consumeMaterial(id, "ORE", 3, consumptionKey);
        }

        try (var second = new SpringApplicationBuilder(IdleInventoryApplication.class)
                .profiles("postgres").web(WebApplicationType.NONE).run()) {
            try {
                assertThat(second.getBean(GetAdventurerUseCase.class).get(id).name()).isEqualTo("Restart test");
                assertThat(second.getBean(GetMaterialUseCase.class).getMaterial(id, "ORE").quantity()).isEqualTo(2);
                assertThat(second.getBean(AddMaterialUseCase.class).addMaterial(id, "ORE", 5, entryKey).quantity()).isEqualTo(5);
                assertThat(second.getBean(ConsumeMaterialUseCase.class).consumeMaterial(id, "ORE", 3, consumptionKey).quantity()).isEqualTo(2);
                assertThat(second.getBean(GetMaterialUseCase.class).getMaterial(id, "ORE").quantity()).isEqualTo(2);
                assertThat(second.getBean(com.idleinventory.application.port.out.AdventurerRepository.class)
                        .findVersionedById(id).orElseThrow().version()).isEqualTo(3);
                var recovered = second.getBean(com.idleinventory.application.port.out.AdventurerRepository.class)
                        .findById(id).orElseThrow();
                assertThat(recovered.equipmentInventory()).isEmpty();
                assertThat(recovered.getEquipment(id).type()).isEqualTo(sword);
                assertThat(recovered.equippedAt(EquipmentSlot.MAIN_HAND).orElseThrow().id()).isEqualTo(id);
                assertThat(recovered.equippedAt(EquipmentSlot.OFF_HAND).orElseThrow().id()).isEqualTo(id);
                assertThat(recovered.getEquipment(id).equipmentCode()).isEqualTo(" SWORD ");
                assertThat(recovered.getEquipment(id).isLocked()).isTrue();
            } finally {
                var jdbc = second.getBean(JdbcTemplate.class);
                jdbc.update("DELETE FROM material_stocks WHERE adventurer_id = ?", id);
                jdbc.update("DELETE FROM adventurers WHERE id = ?", id);
            }
        }
    }
}
