package com.idleinventory.adapter.out.memory;

import java.util.UUID;
import com.idleinventory.support.EquipmentUseCaseChecks;
import org.junit.jupiter.api.Test;

class EquipmentUseCasesTest {
    @Test void managesEquipmentPreservingMaterialsVersionsAndReceipts() {
        EquipmentUseCaseChecks.completeFlow(new InMemoryAdventurerRepository(), UUID.randomUUID(), UUID.randomUUID());
    }
}
