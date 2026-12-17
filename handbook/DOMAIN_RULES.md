# Invariantes y garantías de aplicación

El aventurero es la unidad de consistencia. Las cinco primeras filas describen identidad e inventario; las últimas distinguen coordinación y persistencia de las reglas del dominio.

| Comportamiento observable | Implementación de referencia | Pruebas |
| --- | --- | --- |
| UUID obligatorio, nombre no nulo ni en blanco. El alta empieza con ambas colecciones vacías. Un UUID duplicado no sustituye al original. | [Adventurer](../src/main/java/com/idleinventory/domain/Adventurer.java) | [AdventurerTest](../src/test/java/com/idleinventory/domain/AdventurerTest.java), [AdventurerServiceTest](../src/test/java/com/idleinventory/application/AdventurerServiceTest.java), [AdventurerHttpTest](../src/test/java/com/idleinventory/adapter/in/rest/AdventurerHttpTest.java) |
| Cada movimiento requiere un entero positivo. El saldo empieza en cero y no puede bajar de cero ni superar 2 147 483 647. Un fallo no cambia el saldo. | [MaterialStock](../src/main/java/com/idleinventory/domain/MaterialStock.java) | [MaterialStockTest](../src/test/java/com/idleinventory/domain/MaterialStockTest.java) |
| El código no puede ser nulo ni estar en blanco. Se respetan espacios y mayúsculas. Un código ausente devuelve cero; el listado solo muestra saldos positivos en orden natural de código. | [MaterialWarehouse](../src/main/java/com/idleinventory/domain/MaterialWarehouse.java) | [MaterialWarehouseTest](../src/test/java/com/idleinventory/domain/MaterialWarehouseTest.java), [MaterialInventoryTest](../src/test/java/com/idleinventory/application/MaterialInventoryTest.java) |
| Cada pieza tiene UUID y código no vacío ni en blanco. Se crea desbloqueada. El bloqueo impide retirarla, no consultarla. | [EquipmentItem](../src/main/java/com/idleinventory/domain/EquipmentItem.java) | [EquipmentItemTest](../src/test/java/com/idleinventory/domain/EquipmentItemTest.java), [EquipmentInventoryTest](../src/test/java/com/idleinventory/domain/EquipmentInventoryTest.java) |
| El UUID es único dentro del inventario, el código puede repetirse. Una pieza ausente no equivale a stock cero. Las copias no comparten estado mutable. | [EquipmentInventory](../src/main/java/com/idleinventory/domain/EquipmentInventory.java) | [AdventurerEquipmentTest](../src/test/java/com/idleinventory/domain/AdventurerEquipmentTest.java), [EquipmentRepositoryChecks](../src/test/java/com/idleinventory/support/EquipmentRepositoryChecks.java) |
| Consultar o solicitar el bloqueo actual no escribe. Un cambio efectivo preserva los materiales y exige la versión leída. | [EquipmentService](../src/main/java/com/idleinventory/application/EquipmentService.java) | [EquipmentServiceTest](../src/test/java/com/idleinventory/application/EquipmentServiceTest.java), [EquipmentUseCaseChecks](../src/test/java/com/idleinventory/support/EquipmentUseCaseChecks.java) |
| Una escritura obsoleta no sustituye el estado aceptado, incluso si afecta a otra colección. La versión corresponde al aventurero. | [AdventurerRepository](../src/main/java/com/idleinventory/application/port/out/AdventurerRepository.java) | [OptimisticLockingChecks](../src/test/java/com/idleinventory/support/OptimisticLockingChecks.java), [ConcurrentEquipmentHttpTest](../src/test/java/com/idleinventory/adapter/in/rest/ConcurrentEquipmentHttpTest.java) |
| Solo los movimientos de materiales guardan recibo. La misma clave por aventurero exige operación, código exacto y cantidad iguales. Un rechazo no consume la clave. | [MaterialService](../src/main/java/com/idleinventory/application/MaterialService.java) | [IdempotencyChecks](../src/test/java/com/idleinventory/support/IdempotencyChecks.java), [IdempotencyHttpTest](../src/test/java/com/idleinventory/adapter/in/rest/IdempotencyHttpTest.java) |

**Ejemplo de reconciliación.** Una entrada de 5 con clave A y un consumo de 3 con clave B dejan 2. Reenviar A devuelve 5, no 7: se devuelve el resultado original y el saldo sigue siendo 2. Para equipo, tras perder la respuesta de un alta, se consulta el UUID de pieza en lugar de aplicar este mecanismo. Véanse los [errores y ejemplos HTTP](API_CONTRACTS.md).

## Equipo activo del aventurero

El [contrato de repositorio](../src/test/java/com/idleinventory/support/EquipmentRepositoryChecks.java) comprueba en memoria y PostgreSQL que la clasificación y las asignaciones sobreviven a la recarga, a los movimientos de materiales y a los conflictos de versión.

Las ocho [ranuras](../src/main/java/com/idleinventory/domain/EquipmentSlot.java) empiezan vacías. El [tipo de pieza](../src/main/java/com/idleinventory/domain/EquipmentType.java) determina qué ranuras ocupa, no el código. Las piezas creadas sin tipo siguen siendo válidas en el almacén, pero no se pueden equipar (`UNCLASSIFIED`).

| Pieza | Destino y ocupación |
| --- | --- |
| Arma de una mano | `MAIN_HAND` u `OFF_HAND`. Permite dos armas o arma principal y escudo. |
| Arma de dos manos | Desde cualquiera de las manos ocupa ambas con un solo UUID. |
| Escudo | Solo `OFF_HAND`. |
| Casco, armadura de pecho y botas | `HEAD`, `CHEST` y `FEET`, respectivamente. |
| Anillo | Se elige `RING_LEFT` o `RING_RIGHT`. Dos anillos pueden compartir código, no UUID. |
| Collar | Solo `NECKLACE`. |

Cada modelo de arma combina una familia (`SWORD`, `AXE`, `BOW`, `DAGGER`, `STAFF`, `SPEAR` o `HAMMER`) con un agarre independiente (`ONE_HANDED` o `TWO_HANDED`).

El [inventario](../src/main/java/com/idleinventory/domain/EquipmentInventory.java) mantiene una única pieza por UUID. El listado solo muestra las almacenadas; la consulta por UUID y el bloqueo funcionan también sobre las equipadas. El bloqueo no impide cambiar de equipo. Para retirar una pieza debe estar almacenada y desbloqueada.

Solo se equipa una pieza almacenada y compatible. La validación precede a la sustitución: un rechazo no cambia el estado. Cada pieza desplazada vuelve al almacén y libera todas sus ranuras. Por ejemplo, sustituir un arma de dos manos por un escudo deja libre la mano principal. Desequipar desde cualquiera de las manos también libera ambas si el arma es de dos manos. Desequipar una ranura vacía no cambia nada.

Las [pruebas de ranuras](../src/test/java/com/idleinventory/domain/EquipmentSlotsTest.java) cubren estas transiciones, la conservación de UUID, código, tipo y bloqueo y el aislamiento de las consultas y copias profundas.
