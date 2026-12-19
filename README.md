# IdleInventory

Aplicación web de gestión de inventario para un RPG idle. Cada aventurero tiene un almacén de materiales acumulables y un inventario de piezas individuales. La interfaz permite crear o cargar un aventurero, registrar entradas y consumos, y añadir, proteger o retirar piezas. El dominio, los casos de uso y ambos repositorios admiten [equipamiento por ranuras](handbook/DOMAIN_RULES.md), al igual que la [API REST](handbook/API_CONTRACTS.md#equipamiento-activo). La web aún no permite equipar ni desequipar.

## Ejecutar en local

Requisito: JDK 21 y acceso a Internet en la primera ejecución para descargar Maven y las dependencias. Se incluye Maven Wrapper.

Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

Linux / macOS:

```sh
./mvnw spring-boot:run
```

La aplicación escucha en `http://localhost:8080`. `GET /actuator/health` devuelve HTTP 200 y un JSON con `"status":"UP"` cuando está disponible. Solo se expone el endpoint de salud de Actuator, sin detalles internos.

Para probar el flujo, crea un aventurero con **Generar UUID**, un nombre y **Crear aventurero**. Añade 5 unidades de ORE y consume 3: deben quedar 2. Añade una pieza, bloquéala y comprueba que no se puede borrar. En memoria los datos se pierden al reiniciar; para conservarlos, utiliza [PostgreSQL](handbook/POSTGRES.md).

## Documentación

| Para… | Consulta |
| --- | --- |
| Retomar el proyecto o revisar un incremento | [Contexto técnico](handbook/PROJECT_CONTEXT.md) · [Continuidad](handbook/CONTINUITY.md) |
| Distinguir capacidades y planes | [Visión](handbook/PRODUCT_VISION.md) · [Hoja de ruta](handbook/ROADMAP.md) |
| Entender el diseño | [Arquitectura](handbook/ARCHITECTURE.md) · [Decisiones](handbook/decisions/README.md) |
| Comprobar un comportamiento | [Reglas y pruebas](handbook/DOMAIN_RULES.md) · [Contratos REST](handbook/API_CONTRACTS.md) · [Interfaz](handbook/WEB.md) |
| Preparar y validar cambios | [Contribución](CONTRIBUTING.md) · [Pruebas](handbook/TESTING.md) |

## Licencia

Este proyecto se distribuye bajo la licencia MIT. Consulta [LICENSE](./LICENSE).
