# Contratos HTTP

Base local: `http://localhost:8080`. Los ejemplos se ejecutan en orden sobre un almacén nuevo. Los POST utilizan JSON. Los identificadores de aventurero y pieza los genera el cliente.

- `GET /actuator/health`: 200 con `status: "UP"` si el servicio está disponible.
- `GET /api/config`: 200 con `{"persistent":false}` en memoria o `{"persistent":true}` con el perfil postgres. No expone datos de conexión.

Véanse los [controladores](../src/main/java/com/idleinventory/adapter/in/rest/) y las [pruebas HTTP](../src/test/java/com/idleinventory/adapter/in/rest/).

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
| Añadir | `POST` (base) | 201, pieza creada y cabecera Location. |
| Listar | `GET` (base) | 200, solo piezas almacenadas, ordenadas por UUID. |
| Consultar | `GET /{equipmentId}` | 200, pieza almacenada o equipada. |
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

Si se omite `type`, la pieza queda sin clasificar. Las respuestas de alta, consulta, bloqueo y desbloqueo conservan los campos anteriores y añaden `type`. Los clientes que validen el número exacto de campos deben admitir esta ampliación:

```json
{
  "adventurerId": "123e4567-e89b-42d3-a456-426614174000",
  "equipmentId": "550e8400-e29b-41d4-a716-446655440000",
  "equipmentCode": "SWORD",
  "type": "UNCLASSIFIED",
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
| 409 | Tipo incompatible con la ranura o pieza sin clasificar. | `equipment-incompatible` |
| 409 | Se intenta equipar de nuevo o retirar una pieza equipada. | `equipment-equipped` |
| 409 | Intento de retirar una pieza bloqueada. | `equipment-locked` |
| 409 | Otra operación modificó el aventurero desde la lectura. | `concurrent-modification` |
| 415 | Content-Type no admitido en el alta o al equipar. | `http-415` |

Los identificadores y códigos del alta deben ser cadenas JSON: no se convierten números o booleanos. Una operación rechazada mantiene equipo y materiales. Consultar y solicitar un estado de bloqueo ya existente no guarda ni incrementa la versión. Una modificación efectiva utiliza la versión leída; los conflictos no se reintentan automáticamente.

Retirar una pieza almacenada y desbloqueada devuelve 204; repetir el borrado devuelve 404. Las operaciones de equipo no requieren `Idempotency-Key` ni incorporan deduplicación de peticiones. Los bloqueos sin cambios son operaciones sin escritura, pero no representan una garantía de deduplicación histórica. Los movimientos idempotentes de materiales mantienen su contrato y resultados originales.

### Ejemplo PowerShell

Con el aventurero creado en el primer ejemplo:

```powershell
$adventurerId = '550e8400-e29b-41d4-a716-446655440000'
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

## Equipamiento activo

En memoria y PostgreSQL se utiliza la misma base: `/api/adventurers/{adventurerId}/loadout`.

| Petición | Resultado |
| --- | --- |
| `GET` (base) | 200 con las ocho ranuras, incluidas las vacías. |
| `PUT /{slot}` | 204 sin cuerpo. Equipa una pieza almacenada y devuelve al almacén las desplazadas. |
| `DELETE /{slot}` | 204 sin cuerpo. Libera todas las ranuras de la pieza. Si la ranura está vacía no hay escritura ni cambio de versión. |

El alta sigue usando `POST /api/adventurers/{adventurerId}/equipment`. Los valores de `type` son `UNCLASSIFIED`, `SHIELD`, `HELMET`, `CHEST_ARMOR`, `BOOTS`, `RING`, `COLLAR` y `WEAPON`. No se deduce el tipo del código. Solo las armas requieren y admiten `weaponType` (`SWORD`, `AXE`, `BOW`, `DAGGER`, `STAFF`, `SPEAR`, `HAMMER`) y `grip` (`ONE_HANDED` o `TWO_HANDED`). Ambos campos se devuelven únicamente para armas.

Ejemplo de alta de un arma:

```json
{
  "equipmentId": "550e8400-e29b-41d4-a716-446655440001",
  "equipmentCode": "IRON_SWORD",
  "type": "WEAPON",
  "weaponType": "SWORD",
  "grip": "ONE_HANDED"
}
```

Para equiparla, enviar `PUT /api/adventurers/{adventurerId}/loadout/MAIN_HAND` con `Content-Type: application/json` y este cuerpo:

```json
{
  "equipmentId": "550e8400-e29b-41d4-a716-446655440001"
}
```

Respuesta de un GET posterior si el resto de las ranuras estaban vacías:

```json
{
  "adventurerId": "123e4567-e89b-42d3-a456-426614174000",
  "slots": {
    "MAIN_HAND": {
      "equipmentId": "550e8400-e29b-41d4-a716-446655440001",
      "equipmentCode": "IRON_SWORD",
      "type": "WEAPON",
      "weaponType": "SWORD",
      "grip": "ONE_HANDED",
      "locked": false
    },
    "OFF_HAND": null,
    "HEAD": null,
    "CHEST": null,
    "FEET": null,
    "RING_LEFT": null,
    "RING_RIGHT": null,
    "NECKLACE": null
  }
}
```

Los nombres de ranura y clasificación distinguen mayúsculas. Valores desconocidos, campos de clasificación nulos o combinaciones inválidas devuelven 400. Una ranura conocida pero incompatible devuelve 409. Se aplican los [errores de equipo](#errores-de-equipo).

Un arma de dos manos aparece con el mismo UUID en ambas manos. `DELETE /api/adventurers/{adventurerId}/loadout/MAIN_HAND` sin cuerpo libera ambas si están ocupadas por esa arma. El bloqueo no impide equipar ni desequipar. Para cambiar una pieza de ranura hay que desequiparla primero. Repetir el PUT de una pieza ya equipada devuelve 409 sin modificar el estado; si se pierde la respuesta, consultar el equipamiento antes de repetir la operación.
