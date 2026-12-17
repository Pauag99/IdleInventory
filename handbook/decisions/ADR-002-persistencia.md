# ADR-002 · Seleccionar memoria o PostgreSQL por perfil

**Estado:** aceptada (registro retrospectivo).

## Contexto

La ejecución básica debe funcionar sin base externa y la persistencia debe sobrevivir a reinicios cuando se solicita.

## Decisión

Sin postgres se usa memoria; con postgres se usa JDBC con migraciones Flyway. Ambos adaptadores reconstruyen copias independientes del aventurero.

## Alternativas y consecuencias

Frente a exigir PostgreSQL siempre, se simplifica la ejecución local a cambio de mantener dos implementaciones. No se transfieren datos entre perfiles y la suite básica no demuestra equivalencia SQL.

## Evidencia

[Adaptadores](../../src/main/java/com/idleinventory/adapter/out/), [migraciones](../../src/main/resources/db/migration/) y [pruebas de configuración](../../src/test/java/com/idleinventory/configuration/).
