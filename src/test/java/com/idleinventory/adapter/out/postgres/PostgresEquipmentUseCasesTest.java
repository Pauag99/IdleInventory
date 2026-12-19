package com.idleinventory.adapter.out.postgres;

import java.util.UUID;
import com.idleinventory.application.EquipmentService;
import com.idleinventory.application.port.in.*;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.support.EquipmentUseCaseChecks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
@ActiveProfiles("postgres")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PostgresEquipmentUseCasesTest {
    @Autowired private AdventurerRepository repository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationContext context;
    private final UUID id = UUID.randomUUID();
    private final UUID otherId = UUID.randomUUID();
    @AfterEach void cleanup() {
        for (var testId : new UUID[]{id, otherId}) {
            jdbc.update("DELETE FROM material_stocks WHERE adventurer_id = ?", testId);
            jdbc.update("DELETE FROM adventurers WHERE id = ?", testId);
        }
    }
    @Test void managesEquipmentPreservingMaterialsVersionsAndReceipts() {
        EquipmentUseCaseChecks.completeFlow(repository, id, otherId, context.getBean(EquipmentService.class));
    }
    @Test void exposesAllEquipmentPortsThroughTheConfiguredService() {
        var service = context.getBean(EquipmentService.class);
        for (var port : new Class<?>[]{AddEquipmentUseCase.class, GetEquipmentUseCase.class,
                GetEquipmentInventoryUseCase.class, LockEquipmentUseCase.class, UnlockEquipmentUseCase.class,
                EquipItemUseCase.class, UnequipItemUseCase.class, GetActiveEquipmentUseCase.class,
                RemoveEquipmentUseCase.class}) {
            assertThat(context.getBean(port)).isSameAs(service);
        }
    }
}
