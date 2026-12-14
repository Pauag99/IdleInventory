package com.idleinventory.configuration;

import com.idleinventory.adapter.out.memory.InMemoryAdventurerRepository;
import com.idleinventory.application.AdventurerService;
import com.idleinventory.application.MaterialService;
import com.idleinventory.application.port.out.AdventurerRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class AdventurerConfiguration {

    @Bean
    AdventurerRepository adventurerRepository() {
        return new InMemoryAdventurerRepository();
    }

    @Bean
    AdventurerService adventurerService(AdventurerRepository repository) {
        return new AdventurerService(repository);
    }

    @Bean
    MaterialService materialService(AdventurerRepository repository) {
        return new MaterialService(repository);
    }
}
