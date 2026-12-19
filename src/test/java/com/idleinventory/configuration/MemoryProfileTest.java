package com.idleinventory.configuration;

import com.idleinventory.adapter.out.memory.InMemoryAdventurerRepository;
import com.idleinventory.application.port.out.AdventurerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class MemoryProfileTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void defaultProfileNeedsNoDatabase() {
        assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
        assertThat(context.getBeansOfType(org.flywaydb.core.Flyway.class)).isEmpty();
        assertThat(context.getBean(AdventurerRepository.class)).isInstanceOf(InMemoryAdventurerRepository.class);
        var service = context.getBean(com.idleinventory.application.EquipmentService.class);
        for (var port : new Class<?>[]{com.idleinventory.application.port.in.AddEquipmentUseCase.class,
                com.idleinventory.application.port.in.GetEquipmentUseCase.class,
                com.idleinventory.application.port.in.GetEquipmentInventoryUseCase.class,
                com.idleinventory.application.port.in.LockEquipmentUseCase.class,
                com.idleinventory.application.port.in.UnlockEquipmentUseCase.class,
                com.idleinventory.application.port.in.EquipItemUseCase.class,
                com.idleinventory.application.port.in.UnequipItemUseCase.class,
                com.idleinventory.application.port.in.GetActiveEquipmentUseCase.class,
                com.idleinventory.application.port.in.RemoveEquipmentUseCase.class}) {
            assertThat(context.getBean(port)).isSameAs(service);
        }
    }
}
