# ADR-004 · Separar las piezas de sus asignaciones a ranuras

**Estado:** aceptada.

## Contexto

Una pieza almacenada no ocupa ninguna ranura; un arma de dos manos ocupa dos sin duplicarse. El [issue #48](https://github.com/Pauag99/IdleInventory/issues/48) requiere recuperar exactamente ese estado sin reclasificar las piezas históricas.

## Decisión

Guardar cada pieza, almacenada o equipada, en `equipment_items`. Solo las armas tienen familia y agarre, ambos obligatorios. Guardar cada ocupación en `equipment_slots`, con clave primaria por aventurero y ranura y clave foránea por aventurero y pieza. Dos filas pueden apuntar a la misma arma.

SQL controla las clasificaciones, las ranuras conocidas, la pertenencia y la unicidad por ranura. La compatibilidad y la ocupación completa se validan con las [reglas del dominio](../DOMAIN_RULES.md). Una escritura SQL directa podría dejar una asignación incompatible; JDBC rechaza su lectura. No se admiten escrituras externas como vía de gestión del equipo.

La actualización conserva la transacción y la versión del [ADR-003](ADR-003-consistencia.md). Los recibos siguen correspondiendo solo a materiales.

## Alternativas y consecuencias

Una columna de ranura en la pieza evitaría otra tabla, pero obligaría a deducir la segunda mano y complicaría detectar colisiones. La tabla separada añade hasta ocho escrituras de asignación por aventurero y permite consultar cada mano de forma explícita. Los nombres de tipos y ranuras son datos persistidos: renombrarlos requiere una migración.

## Evidencia

- [Esquema V6](../../src/main/resources/db/migration/V6__persist_equipment_slots.sql) y [adaptador JDBC](../../src/main/java/com/idleinventory/adapter/out/postgres/JdbcAdventurerRepository.java).
- [Migración de datos previos](../../src/test/java/com/idleinventory/configuration/PostgresMigrationTest.java), [rollback e integridad](../../src/test/java/com/idleinventory/adapter/out/postgres/JdbcAdventurerRepositoryTest.java) y [reinicio](../../src/test/java/com/idleinventory/configuration/PostgresRestartTest.java).
