package com.idleinventory.configuration;

import com.idleinventory.adapter.out.memory.InMemoryAdventurerRepository;
import com.idleinventory.adapter.out.postgres.JdbcAdventurerRepository;
import com.idleinventory.application.AdventurerService;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.EquipmentService;
import com.idleinventory.application.port.out.AdventurerRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration(proxyBeanMethods = false)
public class AdventurerConfiguration {

    @Bean
    @Profile("!postgres")
    AdventurerRepository adventurerRepository() {
        return new InMemoryAdventurerRepository();
    }

    @Bean
    @Profile("postgres")
    AdventurerRepository postgresAdventurerRepository(JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        return new JdbcAdventurerRepository(jdbc, transactionManager);
    }

    @Bean
    AdventurerService adventurerService(AdventurerRepository repository) {
        return new AdventurerService(repository);
    }

    @Bean
    MaterialService materialService(AdventurerRepository repository) {
        return new MaterialService(repository);
    }

    @Bean
    EquipmentService equipmentService(AdventurerRepository repository) {
        return new EquipmentService(repository);
    }
}
