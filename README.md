# IdleInventory

RPG idle web de gestión de inventario y equipamiento, construido como proyecto público de portfolio con Java 21 y Spring Boot. El juego es el contexto funcional; el objetivo principal es practicar diseño de software y sistemas backend mantenibles: arquitectura hexagonal, REST, PostgreSQL, concurrencia, idempotencia, integración de IA, procesos batch, medición de rendimiento y despliegue en nube.

## Primer alcance

Un aventurero dispone de un almacén. Puede recibir materiales y objetos de equipo, consultar su inventario y equipar o desequipar objetos. El sistema protege el stock, evita borrar objetos bloqueados y conserva la identidad de cada pieza de equipo.

El proyecto se desarrolla por fases y cada incremento se integra mediante issues y commits con intención clara.

## Estado

Base ejecutable con Java 21 y Spring Boot 4.2.0, dominio de materiales, casos de uso, API REST e interfaz web. El perfil por defecto guarda datos en memoria; el perfil `postgres` conserva aventureros y materiales en PostgreSQL entre reinicios.

El dominio también incorpora piezas de equipo individuales, con bloqueo frente al borrado, dentro del inventario de cada aventurero. Ambos repositorios conservan ese equipo junto con los materiales. La aplicación dispone de casos de uso y API REST para añadir, consultar, listar, bloquear, desbloquear y retirar piezas; también se gestionan desde un panel web separado de los materiales.

## Stack previsto

- Java 21 LTS
- Spring Boot
- Maven
- PostgreSQL
- REST
- JUnit y Mockito
- Docker
- Integración de IA detrás de puertos hexagonales

## PostgreSQL local y migraciones

El perfil `postgres` utiliza el adaptador JDBC para registrar y recuperar aventureros y guardar sus materiales. Los datos se conservan entre reinicios de la aplicación y del contenedor mientras se mantenga el volumen. El perfil por defecto mantiene el almacenamiento en memoria, sin necesitar PostgreSQL.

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

Ambos servicios utilizan el mismo puerto de repositorio. La configuración selecciona una única implementación: memoria sin `postgres` y JDBC al activar ese perfil. El dominio y los casos de uso no dependen de JDBC ni de Spring.

El registro y la actualización guardan la identidad y el inventario dentro de una transacción. Si una escritura falla, se revierte la operación completa. Los UUID duplicados conservan el aventurero original; actualizar uno inexistente se rechaza.

La consulta recupera identidad, versión, materiales y equipo mediante una única sentencia parametrizada y reconstruye un objeto de dominio independiente. Las dos colecciones se leen con `UNION ALL`, sin cruzarlas entre sí para evitar duplicar filas. Las modificaciones de dominio solo se guardan explícitamente mediante el repositorio. Las existencias cero no se guardan como materiales disponibles.

Cada aventurero mantiene el inventario de equipo privado, separado del almacén de materiales. Las consultas y las copias profundas conservan UUID, código y bloqueo sin compartir piezas mutables. La tabla `equipment_items` identifica cada pieza por la combinación de aventurero y UUID, exige códigos no nulos ni en blanco según el criterio de Java y conserva mayúsculas y espacios. No se comprueba unicidad de piezas entre aventureros ni se incorporan transferencias.

Registrar o actualizar un aventurero guarda el estado completo: identidad, materiales y equipo. Un fallo revierte todas las escrituras y la versión; un conflicto mantiene íntegro el estado previamente aceptado. Los movimientos de materiales mantienen las piezas y sus bloqueos. Repetir un movimiento idempotente devuelve su resultado original sin cambiar materiales, equipo ni versión. En memoria, estas garantías incluyen el equipo gracias a las copias profundas del aventurero; en PostgreSQL, el equipo participa en la misma transacción del resto del estado.

El puerto devuelve una instantánea del aventurero junto con su versión. Esta información de almacenamiento queda fuera del dominio. Cada actualización exige la versión leída y la incrementa solo si coincide con la almacenada. En memoria, la comparación y el guardado son atómicos; en PostgreSQL, la comprobación y el incremento forman parte de la misma transacción que guarda los materiales. Si el guardado falla, también se revierte la versión.

Dos movimientos distintos que leen la misma versión no pueden sobrescribirse: solo se acepta uno; el otro se rechaza completo. El control es por aventurero, incluso si los movimientos afectan a materiales diferentes. Una lectura nueva permite realizar el siguiente movimiento. La idempotencia descrita más abajo evita duplicar un mismo movimiento; no hay reintentos automáticos ni historial consultable.

El puerto de repositorio ofrece una operación atómica para guardar inventario, versión y resultado de idempotencia. La aplicación proporciona el cambio de negocio sobre una instantánea independiente, sin depender de transacciones de Spring ni SQL. En memoria se coordinan los envíos de la misma clave y se publica el estado completo mediante una actualización atómica. En PostgreSQL una clave primaria compuesta reserva el envío dentro de la transacción: una repetición simultánea espera a que termine el original y recupera su resultado, o puede ejecutarse si el original se revierte. No se confirma una reserva sin resultado. Las claves diferentes conservan la comprobación optimista de versión.

Para comprobar la persistencia manualmente: arranca con `postgres`, crea un aventurero y añade materiales, guarda su UUID, detén Java y vuelve a arrancar con el mismo perfil y base de datos. Utiliza **Cargar existente** para recuperar el mismo aventurero e inventario.

## Forma de trabajo

Cada mejora nace de un issue, se implementa en una rama y termina en uno o varios commits con intención clara. Antes de avanzar se revisan las reglas de dominio, las pruebas, la arquitectura hexagonal y las mediciones relevantes.

## Licencia

Este proyecto se distribuye bajo la licencia MIT. Consulta [LICENSE](./LICENSE).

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

## Interfaz web de materiales

Abre `http://localhost:8080/` después de arrancar la aplicación. La página utiliza HTML, CSS y JavaScript, sin compilación frontend ni dependencias adicionales.

1. Pulsa **Generar UUID**, escribe un nombre y selecciona **Crear aventurero**. Para recuperar un aventurero de esta ejecución, introduce su UUID y pulsa **Cargar existente**.
2. El panel del almacén muestra el código y la cantidad de cada material con existencias, o un mensaje de inventario vacío.
3. Introduce el código exacto, una cantidad entera positiva y la operación para registrar una entrada o un consumo.
4. El inventario se actualiza tras una operación aceptada. **Actualizar** repite únicamente la consulta.

La cabecera y el aviso inferior muestran el modo de almacenamiento confirmado por el servidor. Con memoria, los datos se pierden al reiniciar; con PostgreSQL, se conservan. Guarda el UUID para cargar el aventurero posteriormente. Los materiales se muestran separados del futuro inventario de equipables.

`GET /api/config` devuelve únicamente `{"persistent":false}` en memoria o `{"persistent":true}` con PostgreSQL, sin credenciales ni detalles de conexión. Si no puede consultarse, la interfaz indica que el almacenamiento no está confirmado.

Si se acepta un movimiento pero falla la actualización del inventario, la página lo indica: utiliza **Actualizar** sin repetir el movimiento. Si no se puede confirmar la respuesta de un POST o se recibe un error de servidor, su resultado es desconocido. La página conserva su clave, aventurero, operación, código y cantidad, y ofrece **Reenviar el mismo movimiento**. Este botón utiliza exactamente esos datos, aunque se hayan editado los campos. La interfaz nunca reintenta movimientos automáticamente.

Mientras haya un reenvío pendiente, se pueden consultar las existencias, pero no cambiar de aventurero ni enviar otro movimiento desde el formulario. **Preparar otro movimiento** abandona explícitamente el reenvío y advierte de que el anterior sigue sin confirmar: un movimiento nuevo lleva otra clave y podría repetir su efecto. Los datos de reenvío solo se conservan en la página abierta, no tras cerrarla o recargarla. Una respuesta aceptada o un rechazo confirmado de cliente elimina el reenvío pendiente.

Durante las peticiones se bloquean los formularios para evitar envíos simultáneos desde esta página. Esto no sustituye la idempotencia ni el control de concurrencia del servidor.

Si otro movimiento modifica el aventurero durante la operación, la interfaz pide pulsar **Actualizar**. No repite el POST: consulta el estado y decide después si quieres registrar un nuevo movimiento.

### Comprobaciones de la interfaz

Con Node.js disponible, las comprobaciones de lógica se ejecutan sin instalar paquetes:

```sh
node src/test/js/run-ui-checks.mjs
```

Estas comprobaciones utilizan un DOM y respuestas de red simulados. Cubren altas, cargas, movimientos, rechazos, errores de conexión, claves nuevas, reenvíos explícitos con datos originales, reintentos de consulta y bloqueo de envíos. No sustituyen la revisión visual y de teclado en un navegador real. La adaptación y validación móvil quedan fuera del alcance actual.

## Verificación y empaquetado

```powershell
.\mvnw.cmd verify
java -jar target/idleinventory-0.0.1-SNAPSHOT.jar
```

En Linux / macOS, usa `./mvnw verify`. La prueba de integración arranca el servidor en un puerto aleatorio y comprueba la respuesta HTTP del endpoint de salud. Esta fase no requiere PostgreSQL.

## Casos de uso de equipo

`EquipmentService` implementa seis puertos de entrada y utiliza el repositorio seleccionado por el perfil. El alta recibe UUID del aventurero, UUID de pieza y código exacto; crea una pieza desbloqueada. Las consultas, altas y cambios de bloqueo devuelven vistas inmutables con aventurero, pieza, código y bloqueo; el listado devuelve una colección inmutable ordenada por el orden natural del UUID. Retirar una pieza finaliza sin devolver una entidad de dominio.

Las consultas y las solicitudes del estado de bloqueo ya existente no guardan ni incrementan la versión. Una modificación efectiva guarda el estado completo con la versión leída. Los errores de validación, aventurero inexistente, duplicados, piezas inexistentes o bloqueadas se propagan sin guardar. Los conflictos de versión se propagan sin reintentos automáticos. Se conservan los materiales y resultados de idempotencia anteriores; las operaciones de equipo no incorporan claves de idempotencia propias.

Los puertos y el servicio son Java puro, independientes de Spring y JDBC. La configuración de Spring conecta el mismo servicio con memoria o PostgreSQL. El adaptador REST descrito más abajo delega en estos puertos. No se incorpora equipar o desequipar, ranuras ni estadísticas.

## API de aventureros

El cliente proporciona el UUID. El almacén y las entidades internas no se incluyen en las respuestas.

### Crear un aventurero

`POST /api/adventurers` con `Content-Type: application/json`:

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Ada"
}
```

Devuelve `201 Created`, cabecera `Location: /api/adventurers/550e8400-e29b-41d4-a716-446655440000` y este cuerpo:

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Ada"
}
```

Ejemplo en PowerShell:

```powershell
$body = @{ id = '550e8400-e29b-41d4-a716-446655440000'; name = 'Ada' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/adventurers' -ContentType 'application/json' -Body $body
```

### Consultar un aventurero

`GET /api/adventurers/{id}` devuelve `200 OK` con el mismo formato de respuesta:

```powershell
Invoke-RestMethod -Uri 'http://localhost:8080/api/adventurers/550e8400-e29b-41d4-a716-446655440000'
```

### Errores

| Estado | Motivo |
| --- | --- |
| 400 | UUID inválido, campos obligatorios ausentes o nulos, nombre vacío o en blanco, o JSON mal formado. |
| 404 | Aventurero inexistente. |
| 409 | UUID ya registrado. El aventurero original se conserva. |
| 415 | Content-Type no admitido; debe utilizarse application/json. |

Los errores devuelven `application/problem+json`. Ejemplo para un aventurero inexistente:

```json
{
  "type": "urn:idleinventory:problem:http-404",
  "title": "Not Found",
  "status": 404,
  "detail": "Adventurer not found.",
  "instance": "urn:uuid:123e4567-e89b-12d3-a456-426614174000"
}
```

`instance` identifica cada error y cambia en cada respuesta. El repositorio es compartido entre peticiones. La conservación entre reinicios depende del perfil de almacenamiento activo.

## API de materiales

Estas rutas utilizan el UUID de un aventurero creado previamente y el mismo repositorio que el servicio de aventureros, según el perfil activo.

### Consultar el inventario completo

`GET /api/adventurers/{id}/materials` devuelve `200 OK` con todos los materiales con existencias positivas:

```json
{
  "adventurerId": "550e8400-e29b-41d4-a716-446655440000",
  "materials": [
    { "materialCode": "ORE", "quantity": 5 },
    { "materialCode": "WOOD", "quantity": 7 }
  ]
}
```

Un aventurero sin existencias devuelve `materials: []`. Los materiales consumidos completamente se omiten. Cada código aparece una sola vez, con su cantidad acumulada.

Los resultados son instantáneas ordenadas por el orden natural de `String`, sin normalizar mayúsculas ni espacios. Consultar no cambia el almacén. Este endpoint no incluye paginación, filtros, catálogo ni equipamiento.

```powershell
Invoke-RestMethod -Uri 'http://localhost:8080/api/adventurers/550e8400-e29b-41d4-a716-446655440000/materials'
```

Un UUID inválido devuelve `400`; un aventurero inexistente devuelve `404`. Ambos errores utilizan el formato `application/problem+json` documentado anteriormente.

### Operaciones por material

| Operación | Método y ruta | Cuerpo |
| --- | --- | --- |
| Consultar | `GET /api/adventurers/{id}/materials/{code}` | Sin cuerpo. |
| Añadir | `POST /api/adventurers/{id}/materials/{code}/entries` | `{"amount":5}` |
| Consumir | `POST /api/adventurers/{id}/materials/{code}/consumptions` | `{"amount":3}` |

Las tres operaciones devuelven `200 OK`, `application/json` y la cantidad resultante:

```json
{
  "adventurerId": "550e8400-e29b-41d4-a716-446655440000",
  "materialCode": "ORE",
  "quantity": 2
}
```

Consultar un material sin existencias devuelve cero. Los códigos conservan exactamente sus mayúsculas y espacios: `ORE`, `ore` y ` ORE ` son distintos. Los espacios deben codificarse como `%20` en la URL. Un código vacío o en blanco no es válido.

Los POST de entrada y consumo requieren la cabecera `Idempotency-Key` con un UUID completo. Los GET no la necesitan. Una clave ausente o inválida devuelve HTTP 400.

Ejemplo PowerShell, después de crear el aventurero del ejemplo anterior:

```powershell
$materialUrl = 'http://localhost:8080/api/adventurers/550e8400-e29b-41d4-a716-446655440000/materials/ORE'
$entryKey = [guid]::NewGuid().ToString()
$consumptionKey = [guid]::NewGuid().ToString()
Invoke-RestMethod -Method Post -Uri "$materialUrl/entries" -Headers @{ 'Idempotency-Key' = $entryKey } -ContentType 'application/json' -Body '{"amount":5}'
Invoke-RestMethod -Method Post -Uri "$materialUrl/consumptions" -Headers @{ 'Idempotency-Key' = $consumptionKey } -ContentType 'application/json' -Body '{"amount":3}'
Invoke-RestMethod -Uri $materialUrl
```

El resultado final es un stock de 2 unidades.

### Errores de materiales

Se utiliza el mismo formato `application/problem+json` de la API de aventureros.

| Estado | Motivo |
| --- | --- |
| 400 | UUID o código inválido; cantidad ausente, nula, cero, negativa, decimal o fuera de int; JSON mal formado. Las cantidades deben ser números JSON enteros, no cadenas ni booleanos. |
| 404 | Aventurero inexistente. |
| 409 | Stock insuficiente, desbordamiento, modificación concurrente o clave de idempotencia utilizada con otros datos. |
| 415 | Content-Type no admitido; debe utilizarse application/json. |

Una operación rechazada conserva las existencias. La cantidad máxima acumulada es `2147483647`.

Los conflictos de versión utilizan el tipo `urn:idleinventory:problem:concurrent-modification`, distinto de `urn:idleinventory:problem:http-409` utilizado para stock insuficiente y desbordamiento. Se devuelve HTTP 409 con `application/problem+json`; el movimiento rechazado no cambia datos ni versión. Los formatos de las respuestas correctas no cambian ni exponen la versión interna.

### Idempotencia y concurrencia

La clave se identifica dentro de cada aventurero y queda asociada al tipo de operación, código exacto y cantidad. Una misma clave puede utilizarse para aventureros diferentes.

- Misma clave y mismos datos: HTTP 200 con el mismo cuerpo aceptado originalmente, aunque después haya otros movimientos. No se modifica inventario ni versión. La respuesta repetida no representa necesariamente las existencias actuales; consúltalas con GET.
- Misma clave y datos diferentes: HTTP 409, `application/problem+json`, tipo `urn:idleinventory:problem:idempotency-conflict`. El nuevo envío no modifica nada.
- Dos envíos simultáneos con la misma clave: como máximo un movimiento aplicado; los envíos idénticos recuperan el mismo resultado.
- Una operación rechazada no reserva la clave. Puede utilizarse de nuevo tras corregir la causa del rechazo.
- Un fallo de escritura revierte inventario, versión y resultado de idempotencia juntos.

Para reenviar explícitamente la entrada del ejemplo, utiliza de nuevo `$entryKey` y el mismo cuerpo. Obtendrás la respuesta original con cantidad 5, pero las existencias seguirán siendo 2 tras el consumo. Para registrar otra entrada real, genera una clave nueva.

La concurrencia evita que movimientos distintos sobrescriban cambios ajenos; la idempotencia evita aplicar dos veces el mismo movimiento identificado por su clave. Una clave nueva no se considera un duplicado aunque el contenido sea igual.

Con PostgreSQL se conservan las claves y los resultados entre reinicios; en memoria se pierden junto con los aventureros. No hay caducidad ni limpieza automática de claves, por lo que su almacenamiento crece con los movimientos aceptados. No se incorporan reintentos automáticos ni historial consultable.

## API de equipo

Ruta base: `/api/adventurers/{adventurerId}/equipment`.

El UUID de la pieza lo proporciona el cliente. Se identifica dentro del inventario del aventurero; el mismo código puede aparecer en varias piezas. Los códigos conservan sus mayúsculas y espacios.

| Operación | Método y ruta relativa a la base | Respuesta correcta |
| --- | --- | --- |
| Añadir | `POST /` | 201, pieza creada y cabecera Location. |
| Listar | `GET /` | 200, inventario ordenado por UUID. |
| Consultar | `GET /{equipmentId}` | 200, pieza. |
| Bloquear | `PUT /{equipmentId}/lock` | 200, pieza bloqueada. Sin cuerpo de petición. |
| Desbloquear | `DELETE /{equipmentId}/lock` | 200, pieza desbloqueada. Sin cuerpo de petición. |
| Retirar | `DELETE /{equipmentId}` | 204, sin cuerpo de respuesta. |

Las rutas de colección se utilizan sin barra final. El alta requiere `Content-Type: application/json`:

```json
{
  "equipmentId": "550e8400-e29b-41d4-a716-446655440000",
  "equipmentCode": "SWORD"
}
```

La respuesta del alta, consulta, bloqueo y desbloqueo tiene únicamente estos campos:

```json
{
  "adventurerId": "123e4567-e89b-42d3-a456-426614174000",
  "equipmentId": "550e8400-e29b-41d4-a716-446655440000",
  "equipmentCode": "SWORD",
  "locked": false
}
```

El alta siempre crea una pieza desbloqueada y devuelve `Location: /api/adventurers/{adventurerId}/equipment/{equipmentId}`. El listado devuelve `{"adventurerId":"...","equipment":[]}` o una colección de piezas con el mismo formato. No se exponen entidades internas ni versiones de almacenamiento.

### Errores de equipo

Todos los errores utilizan `application/problem+json`, con `type`, `title`, `status`, `detail` e `instance`, igual que el resto de la API.

| Estado | Motivo | Tipo de problema, tras `urn:idleinventory:problem:` |
| --- | --- | --- |
| 400 | Identificadores que no sean UUID completos, campos obligatorios ausentes o nulos, código vacío o en blanco, tipos incorrectos o JSON mal formado. | `http-400` |
| 404 | Aventurero inexistente. | `http-404` |
| 404 | Pieza inexistente dentro del aventurero indicado. | `equipment-not-found` |
| 409 | UUID de pieza ya presente; no reemplaza la original. | `equipment-duplicate` |
| 409 | Intento de retirar una pieza bloqueada. | `equipment-locked` |
| 409 | Otra operación modificó el aventurero desde la lectura. | `concurrent-modification` |
| 415 | Content-Type no admitido en el alta. | `http-415` |

Los identificadores y códigos del alta deben ser cadenas JSON: no se convierten números o booleanos. Una operación rechazada mantiene equipo y materiales. Consultar y solicitar un estado de bloqueo ya existente no guarda ni incrementa la versión. Una modificación efectiva utiliza la versión leída; los conflictos no se reintentan automáticamente.

Retirar una pieza desbloqueada devuelve 204; repetir el borrado devuelve 404. Las operaciones de equipo no requieren `Idempotency-Key` ni incorporan deduplicación de peticiones. Los bloqueos sin cambios son operaciones sin escritura, pero no representan una garantía de deduplicación histórica. Los movimientos idempotentes de materiales mantienen su contrato y resultados originales.

### Ejemplo PowerShell

Después de crear un aventurero, sustituye su UUID en este ejemplo:

```powershell
$adventurerId = '123e4567-e89b-42d3-a456-426614174000'
$equipmentId = [guid]::NewGuid().ToString()
$equipmentBase = "http://localhost:8080/api/adventurers/$adventurerId/equipment"
$equipmentBody = @{ equipmentId = $equipmentId; equipmentCode = 'SWORD' } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri $equipmentBase -ContentType 'application/json' -Body $equipmentBody
Invoke-RestMethod -Uri $equipmentBase
Invoke-RestMethod -Uri "$equipmentBase/$equipmentId"
Invoke-RestMethod -Method Put -Uri "$equipmentBase/$equipmentId/lock"
# Un borrado en este punto devuelve 409: la pieza está bloqueada.
Invoke-RestMethod -Method Delete -Uri "$equipmentBase/$equipmentId/lock"
Invoke-WebRequest -Method Delete -Uri "$equipmentBase/$equipmentId"
```

Estas operaciones funcionan con el perfil temporal en memoria y con PostgreSQL. No incorporan equipar, desequipar, ranuras ni estadísticas.
## Gestión de equipo en la web

El panel **Equipo** utiliza el aventurero activo y muestra por separado UUID, código exacto, estado de bloqueo y acciones. Al crear o cargar un aventurero se consultan materiales y equipo; el fallo de una consulta no impide la otra. Al cambiar de identidad se elimina inmediatamente el listado anterior.

Para añadir una pieza, introduce su UUID o pulsa **Generar UUID de pieza**, escribe el código y pulsa **Añadir pieza**. La página respeta mayúsculas y espacios del código. Cada fila permite bloquear o desbloquear. **Borrar** está deshabilitado para piezas mostradas como bloqueadas y solicita confirmación identificando la pieza; la API vuelve a comprobar el bloqueo antes de borrarla.

**Actualizar equipo** realiza únicamente un GET. Las operaciones aceptadas actualizan el listado; si el GET posterior falla se conserva el aviso de operación aceptada y se ofrece consultar de nuevo, sin repetirla. Los errores distinguen duplicados, piezas inexistentes, bloqueos y conflictos concurrentes.

Una respuesta desconocida de alta, bloqueo o borrado no provoca reenvíos automáticos. Ante un alta desconocida se conserva el UUID y aparece **Consultar alta pendiente**, que consulta ese UUID mediante GET aunque se hayan editado los campos. Una pieza encontrada no debe volver a crearse. Una consulta que no la encuentra no se presenta como confirmación de fallo del envío original. Las referencias a altas pendientes solo duran mientras la página permanece abierta.

Durante las peticiones se bloquean las operaciones y el cambio de aventurero. Un movimiento de materiales pendiente de resolver también bloquea las modificaciones de equipo, pero permite consultar. Se mantiene el reenvío idempotente de materiales; no se añade idempotencia para equipo.

Los códigos se renderizan como texto. La revisión de interfaz se centra en escritorio; no se incorpora adaptación móvil. Las comprobaciones de `node src/test/js/run-ui-checks.mjs` cubren materiales y equipo con DOM y red simulados, incluidos confirmación de borrado, errores, resultados desconocidos y bloqueos compartidos.

Los campos de código ofrecen sugerencias: ORE, WOOD y STONE para materiales; SWORD, SHIELD y HELMET para equipo. También admiten códigos escritos libremente. Son ejemplos de entrada, no un catálogo ni una restricción del servidor.
