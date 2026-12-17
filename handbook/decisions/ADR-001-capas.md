# ADR-001 · Separar dominio, casos de uso y adaptadores

**Estado:** aceptada (registro retrospectivo).

## Contexto

Las reglas de stock y protección de piezas deben ser iguales para todos los clientes.

## Decisión

Los controladores dependen de puertos de entrada. La aplicación usa un puerto de repositorio y el dominio no importa Spring ni JDBC.

## Alternativas y consecuencias

La alternativa de ejecutar SQL desde el controlador reduciría clases, pero acoplaría las reglas al transporte. La separación exige mantener vistas y conversiones, y permite probar reglas sin servidor.

## Evidencia

[Composición](../../src/main/java/com/idleinventory/configuration/AdventurerConfiguration.java) y [servicios](../../src/test/java/com/idleinventory/application/).
