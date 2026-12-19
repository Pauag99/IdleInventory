# Contexto técnico

IdleInventory es una aplicación Java 21 y Spring Boot MVC con Maven Wrapper. Se ejecuta en memoria sin servicios externos o con PostgreSQL, JDBC y Flyway. La interfaz de escritorio se sirve desde el mismo proceso. Consulta las versiones en [Maven](../pom.xml) y [Compose](../compose.yaml).

| Capacidad disponible | Punto de entrada | Qué comprobar |
| --- | --- | --- |
| Crear y recuperar un aventurero | AdventurerController | UUID del cliente; la respuesta no incluye inventarios. |
| Consultar, añadir y consumir materiales | MaterialInventoryController y MaterialController | Código exacto, cantidad, clave de movimiento y saldo actual. |
| Añadir, listar, consultar, bloquear, desbloquear y retirar equipo | EquipmentController | Identidad por pieza y aventurero; protección frente al borrado. |
| Consultar, equipar y desequipar por ranura | LoadoutController | Ocho ranuras y devolución de piezas sustituidas al almacén. |
| Consultar el modo de almacenamiento | StorageModeController | El dato persistent no es una comprobación de salud. |

El [equipo activo por ranuras](DOMAIN_RULES.md#equipo-activo-del-aventurero) se conserva en ambos repositorios. [PostgreSQL](POSTGRES.md) conserva también la clasificación y las asignaciones tras reiniciar. Los [casos de uso](ARCHITECTURE.md#casos-de-uso-de-equipo) permiten registrar piezas con tipo, consultar las ocho ranuras, equipar, sustituir y desequipar. La [API REST](API_CONTRACTS.md#equipamiento-activo) expone estas operaciones. La web todavía crea piezas sin clasificar y no gestiona ranuras.

Para seguir una petición, parte de los [contratos](API_CONTRACTS.md), localiza su [controlador](../src/main/java/com/idleinventory/adapter/in/rest/) y sigue el [flujo por capas](ARCHITECTURE.md). Las [reglas](DOMAIN_RULES.md) enlazan las pruebas. El perfil activo determina si el estado sobrevive a un reinicio.

La [hoja de ruta](ROADMAP.md) no describe trabajo en curso. Para saber qué está pendiente, sigue el [procedimiento de continuidad](CONTINUITY.md).
