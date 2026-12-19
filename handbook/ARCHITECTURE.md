# Arquitectura y flujo de datos

La aplicación se distribuye como un único proceso Spring Boot. La [web estática](../src/main/resources/static/) consume la misma API que un cliente externo. No accede al almacenamiento.

| Responsabilidad | Dependencias |
| --- | --- |
| [Entrada REST](../src/main/java/com/idleinventory/adapter/in/rest/) | Convierte peticiones en argumentos de los puertos de entrada y vistas en respuestas. ApiExceptionHandler traduce errores. La configuración de almacenamiento se consulta aparte. |
| [Aplicación](../src/main/java/com/idleinventory/application/) | AdventurerService, MaterialService y EquipmentService implementan [casos de uso](../src/main/java/com/idleinventory/application/port/in/). Coordinan el dominio y el [puerto de salida](../src/main/java/com/idleinventory/application/port/out/), sin SQL ni Spring. |
| [Dominio](../src/main/java/com/idleinventory/domain/) | Adventurer contiene MaterialWarehouse y EquipmentInventory. Protege las [invariantes](DOMAIN_RULES.md) sin depender de HTTP, aplicación ni persistencia. |
| [Salida](../src/main/java/com/idleinventory/adapter/out/) | Memoria y JDBC implementan AdventurerRepository. Cada adaptador garantiza aislamiento de copias, control de versión y atomicidad. |
| [Composición](../src/main/java/com/idleinventory/configuration/AdventurerConfiguration.java) | Spring selecciona memoria con !postgres o JDBC con postgres e inyecta el repositorio en los servicios. |

## Recorrido de una entrada de material

1. MaterialController recibe código, cantidad y clave. MaterialService describe el movimiento y entrega al repositorio la operación sobre una copia.
2. El repositorio comprueba la clave para ese aventurero. Si hay recibo compatible, devuelve la vista original sin volver a ejecutar el cambio. Si los datos difieren, rechaza la petición.
3. Para una clave nueva, el dominio comprueba la suma. El adaptador confirma inventario, versión y recibo juntos o descarta el cambio. La versión nunca forma parte del DTO.
4. El cliente consulta el listado para obtener el saldo actual: el recibo puede ser anterior a otros consumos.

El [adaptador JDBC](POSTGRES.md) reconstruye ambas colecciones en una lectura. Al compartir versión, una operación de equipo puede competir con un movimiento de materiales. Véanse las [decisiones](decisions/README.md).

## Casos de uso de equipo

`EquipmentService` implementa nueve puertos de entrada y utiliza el repositorio seleccionado por el perfil. El alta recibe UUID del aventurero, UUID de pieza y código exacto. La pieza se crea desbloqueada y admite un tipo explícito; si se omite, se usa `UNCLASSIFIED` sin inferirlo del código. Las consultas, altas y cambios de bloqueo devuelven vistas inmutables con aventurero, pieza, código, tipo (incluidos familia y agarre para armas) y bloqueo; el listado devuelve una colección inmutable ordenada por el orden natural del UUID. Retirar una pieza finaliza sin devolver una entidad de dominio.

Las consultas, el desequipamiento de una ranura vacía y las solicitudes del estado de bloqueo ya existente no guardan ni incrementan la versión. Una modificación efectiva guarda el estado completo con la versión leída. Los errores de validación, aventurero inexistente, duplicados, piezas inexistentes o bloqueadas se propagan sin guardar. Los conflictos de versión se propagan sin reintentos automáticos. Se conservan los materiales y resultados de idempotencia anteriores; las operaciones de equipo no incorporan claves de idempotencia propias.

Los puertos y el servicio son Java puro, independientes de Spring y JDBC. La configuración de Spring conecta el mismo servicio con memoria o PostgreSQL. El adaptador REST descrito en los [contratos](API_CONTRACTS.md) delega en estos puertos. El [aventurero](../src/main/java/com/idleinventory/domain/Adventurer.java) delega la gestión de ranuras en su inventario. El adaptador separa el almacén (`equipment`) del equipo activo (`loadout`). Convierte los tipos del dominio a campos JSON y las ranuras vacías a `null`. Los conflictos de ranura y de pieza ya equipada tienen excepciones específicas para distinguirlos de los errores de formato y de concurrencia.

`EquipItemUseCase` y `UnequipItemUseCase` delegan las sustituciones y la liberación de ranuras en el dominio. `GetActiveEquipmentUseCase` devuelve una [vista inmutable](../src/main/java/com/idleinventory/application/port/in/ActiveEquipmentView.java) de las ocho ranuras en una sola lectura. Una ranura libre contiene `Optional.empty()`; las dos manos de un arma de dos manos muestran el mismo UUID. El listado de almacén excluye las piezas equipadas, que siguen disponibles por UUID. El [contrato compartido](../src/test/java/com/idleinventory/support/EquipmentUseCaseChecks.java) comprueba el flujo con ambos repositorios.
