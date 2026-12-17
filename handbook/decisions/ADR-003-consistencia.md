# ADR-003 · Versionar el aventurero y registrar recibos de materiales

**Estado:** aceptada (registro retrospectivo).

## Contexto

Dos escrituras pueden partir de la misma lectura. Además, el cliente puede perder la respuesta de una entrada ya confirmada.

## Decisión

Comparar la versión del aventurero al guardar. Para movimientos de materiales, confirmar estado, nueva versión y recibo identificado por aventurero y clave en una sola operación atómica.

## Alternativas y consecuencias

La versión por sí sola no distingue un reenvío de otro movimiento. Compartir versión puede provocar conflictos entre colecciones. Los recibos crecen sin caducidad y no se aplican al equipo.

## Evidencia

[Puerto](../../src/main/java/com/idleinventory/application/port/out/AdventurerRepository.java) y [contratos compartidos](../../src/test/java/com/idleinventory/support/).
