# Estrategia de pruebas

Desde la raíz, con JDK 21, verifica la versión efectiva con `.\mvnw.cmd -v`. En Linux y macOS sustituye `.\mvnw.cmd` por `./mvnw`. La primera ejecución requiere red. Para la línea base deja POSTGRES_TESTS sin definir.

## Verificación y empaquetado

```powershell
.\mvnw.cmd clean verify
java -jar target/idleinventory-0.0.1-SNAPSHOT.jar
```

En Linux / macOS, usa `./mvnw verify`. La prueba de integración arranca el servidor en un puerto aleatorio y comprueba la respuesta HTTP del endpoint de salud. Esta fase no requiere PostgreSQL.

Detén el proceso con Ctrl+C tras comprobar la salud. El comando de empaquetado no ejecuta las pruebas JavaScript.

| Cambio | Evidencia esperada |
| --- | --- |
| Dominio | Prueba del caso válido y límites; ante un rechazo, comprobar también el estado posterior. Véase la [matriz de reglas](DOMAIN_RULES.md). |
| Servicio o puerto | Pruebas de aplicación y contratos compartidos en [support](../src/test/java/com/idleinventory/support/); comprobar escrituras omitidas y conflictos. |
| REST | Pruebas HTTP de estado, cabeceras, cuerpo y errores; contrastar los [ejemplos](API_CONTRACTS.md). |
| Repositorio o migración | Ejecutar también la [suite PostgreSQL](POSTGRES.md) con base local de pruebas y POSTGRES_TESTS=true. Revisar migración de datos previos, rollback y reinicio. |
| Web | Con Node.js, ejecutar `node src/test/js/run-ui-checks.mjs` sin instalar paquetes. Revisar en escritorio el [flujo manual](WEB.md), foco por teclado, confirmación de borrado y recuperación ante errores. |
| Documentación | Seguir el [procedimiento de incorporación](CONTINUITY.md) sin notas locales, comprobar enlaces y comparar ejemplos con código y pruebas. |

Para aislar un fallo: `.\mvnw.cmd "-Dtest=MaterialStockTest" test`. Después repite la verificación completa. Consulta los informes de Surefire en `target/surefire-reports/` y comunica por separado fallos, errores y omisiones. Un resultado verde en memoria no valida JDBC; el DOM simulado no valida la presentación visual.
