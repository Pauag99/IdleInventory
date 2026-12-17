# PostgreSQL local y migraciones

El perfil `postgres` utiliza el adaptador JDBC para registrar y recuperar aventureros y guardar sus materiales y equipo. Los datos se conservan entre reinicios de la aplicación y del contenedor mientras se mantenga el volumen. El perfil por defecto mantiene el almacenamiento en memoria, sin necesitar PostgreSQL.

Requisitos adicionales para esta sección: Docker Desktop con el motor Linux arrancado y Docker Compose.

### Preparar y arrancar la base de datos

Desde la raíz del proyecto, crea `.env` si todavía no existe:

```powershell
Copy-Item .env.example .env
```

Revisa los valores locales de `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_PORT` y `POSTGRES_HOST`. El fichero de ejemplo no contiene credenciales reales; `.env` permanece excluido de Git. No sobrescribas un `.env` existente.

```powershell
docker compose config --quiet
docker compose up -d --wait
docker compose ps
```

Se utiliza la imagen oficial `postgres:18.7-trixie`, con comprobación de salud. El puerto se publica únicamente en `127.0.0.1`. El volumen `postgres_data` se monta en `/var/lib/postgresql`, la ubicación utilizada por la imagen para PostgreSQL 18.

Si el puerto 5432 ya está ocupado, cambia `POSTGRES_PORT` en `.env`. `POSTGRES_HOST` es el host al que se conecta Java; Docker Compose publica siempre el servicio en localhost.

Los valores de base de datos y usuario inicializan un volumen vacío. Cambiarlos después en `.env` no modifica automáticamente las credenciales de un volumen existente.

### Ejecutar las migraciones

```powershell
.\mvnw.cmd verify
java -jar target/idleinventory-0.0.1-SNAPSHOT.jar --spring.profiles.active=postgres
```

El perfil `postgres` carga opcionalmente `.env` de la raíz como un fichero de propiedades. Las variables de entorno del proceso tienen prioridad. Usa valores simples `CLAVE=valor`, sin `export` ni comillas de shell.

Flyway aplica las migraciones SQL de `src/main/resources/db/migration` al arrancar:

- `V1`: tablas `adventurers` y `material_stocks`, claves primarias, clave foránea y restricciones iniciales.
- `V2`: validación de nombres y códigos en blanco alineada con `String.isBlank()` de Java, incluidos espacios Unicode e independientemente de la colación.
- `V3`: versión no negativa del aventurero para controlar actualizaciones concurrentes; los aventureros existentes empiezan en cero y conservan sus materiales.
- `V4`: resultados de idempotencia por aventurero y clave UUID, sin modificar los aventureros ni materiales existentes.
- `V5`: piezas de equipo por aventurero, con UUID, código exacto y bloqueo. Los aventureros existentes comienzan sin equipo y conservan materiales, versiones y resultados de idempotencia.
- [V6](../src/main/resources/db/migration/V6__persist_equipment_slots.sql): añade clasificación, familia de arma y agarre a las piezas. Las anteriores quedan almacenadas como `UNCLASSIFIED`, sin inferir su tipo del código. La tabla `equipment_slots` empieza vacía.

`material_stocks` utiliza una clave por aventurero y código exacto. Los códigos distinguen mayúsculas y conservan sus espacios. La cantidad es un entero no nulo y no negativo.

Flyway conserva el historial en `flyway_schema_history`. Los siguientes arranques validan las migraciones y no vuelven a aplicarlas. No modifiques una migración aplicada: añade una nueva versión. No se utilizan Hibernate ni scripts `schema.sql` para generar las tablas.

Sin el perfil `postgres`, la aplicación no configura DataSource ni Flyway y arranca sin PostgreSQL. Si se activa el perfil y la conexión falla, el arranque falla en lugar de omitir las migraciones.

### Pruebas contra PostgreSQL real

Con el contenedor saludable y `.env` preparado:

```powershell
$env:POSTGRES_TESTS = 'true'
.\mvnw.cmd clean verify
Remove-Item Env:POSTGRES_TESTS
```

Las pruebas de PostgreSQL son optativas: la verificación normal no requiere Docker. Comprueban migraciones, restricciones, contrato JDBC, rollback, flujos HTTP y recuperación tras recrear la aplicación. Utilizan UUID propios y revierten las operaciones o retiran sus datos al terminar, sin vaciar las tablas existentes.

### Detener y conservar datos

```powershell
docker compose stop
docker compose up -d --wait
```

Para recrear el contenedor conservando el volumen:

```powershell
docker compose up -d --force-recreate --wait
```

El volumen conserva únicamente los datos escritos con el perfil `postgres`, no los datos del perfil en memoria. No se transfieren automáticamente aventureros entre ambos modos. `docker compose down` conserva el volumen; añadir `-v` lo elimina junto con sus datos.

### Adaptador de persistencia

Los tres servicios utilizan el mismo puerto de repositorio. La configuración selecciona una única implementación: memoria sin `postgres` y JDBC al activar ese perfil. El dominio y los casos de uso no dependen de JDBC ni de Spring.

El registro y la actualización guardan la identidad y el inventario dentro de una transacción. Si una escritura falla, se revierte la operación completa. Los UUID duplicados conservan el aventurero original; actualizar uno inexistente se rechaza.

Una sola sentencia parametrizada lee identidad, versión, materiales, piezas y asignaciones mediante `UNION ALL`. Así todas las filas pertenecen a la misma instantánea y no se multiplican entre colecciones. Las existencias cero no se guardan como materiales disponibles.

El [adaptador JDBC](../src/main/java/com/idleinventory/adapter/out/postgres/JdbcAdventurerRepository.java) guarda cada pieza una vez y después inserta una fila por ranura ocupada. Al actualizar, la eliminación de las piezas anteriores elimina sus asignaciones en cascada dentro de la misma transacción. Al leer, el adaptador agrupa las ranuras por UUID y exige que el conjunto coincida con el que requiere el dominio. Una asignación incompleta o incompatible provoca un error de integridad, no una reparación silenciosa. Véase [ADR-004](decisions/ADR-004-equipo.md).

Cada aventurero mantiene el inventario de equipo privado, separado del almacén de materiales. Las consultas y las copias profundas conservan UUID, código y bloqueo sin compartir piezas mutables. La tabla `equipment_items` identifica cada pieza por la combinación de aventurero y UUID, exige códigos no nulos ni en blanco según el criterio de Java y conserva mayúsculas y espacios. No se comprueba unicidad de piezas entre aventureros ni se incorporan transferencias.

Registrar o actualizar un aventurero guarda el estado completo: identidad, materiales y equipo. Un fallo revierte todas las escrituras y la versión; un conflicto mantiene íntegro el estado previamente aceptado. Los movimientos de materiales mantienen las piezas y sus bloqueos. Repetir un movimiento idempotente devuelve su resultado original sin cambiar materiales, equipo ni versión. En memoria, estas garantías incluyen el equipo gracias a las copias profundas del aventurero; en PostgreSQL, el equipo participa en la misma transacción del resto del estado.

El puerto devuelve una instantánea del aventurero junto con su versión. Esta información de almacenamiento queda fuera del dominio. Cada actualización exige la versión leída y la incrementa solo si coincide con la almacenada. En memoria, la comparación y el guardado son atómicos; en PostgreSQL, la comprobación y el incremento forman parte de la misma transacción que guarda los materiales. Si el guardado falla, también se revierte la versión.

Dos movimientos distintos que leen la misma versión no pueden sobrescribirse: solo se acepta uno; el otro se rechaza completo. El control es por aventurero, incluso si los movimientos afectan a materiales diferentes. Una lectura nueva permite realizar el siguiente movimiento. La idempotencia descrita en los [contratos REST](API_CONTRACTS.md) evita duplicar un mismo movimiento; no hay reintentos automáticos ni historial consultable.

El puerto de repositorio ofrece una operación atómica para guardar inventario, versión y resultado de idempotencia. La aplicación proporciona el cambio de negocio sobre una instantánea independiente, sin depender de transacciones de Spring ni SQL. En memoria se coordinan los envíos de la misma clave y se publica el estado completo mediante una actualización atómica. En PostgreSQL una clave primaria compuesta reserva el envío dentro de la transacción: una repetición simultánea espera a que termine el original y recupera su resultado, o puede ejecutarse si el original se revierte. No se confirma una reserva sin resultado. Las claves diferentes conservan la comprobación optimista de versión.

Para comprobar la persistencia manualmente: arranca con `postgres`, crea un aventurero y añade materiales, guarda su UUID, detén Java y vuelve a arrancar con el mismo perfil y base de datos. Utiliza **Cargar existente** para recuperar el mismo aventurero e inventario.
