# IdleInventory

RPG idle web de gestión de inventario y equipamiento, construido como proyecto público de portfolio con Java 21 y Spring Boot. El juego es el contexto funcional; el objetivo principal es practicar diseño de software y sistemas backend mantenibles: arquitectura hexagonal, REST, PostgreSQL, concurrencia, idempotencia, integración de IA, procesos batch, medición de rendimiento y despliegue en nube.

## Primer alcance

Un aventurero dispone de un almacén. Puede recibir materiales y objetos de equipo, consultar su inventario y equipar o desequipar objetos. El sistema protege el stock, evita borrar objetos bloqueados y conserva la identidad de cada pieza de equipo.

El proyecto se desarrolla por fases y cada incremento se integra mediante issues y commits con intención clara.

## Estado

Base ejecutable con Java 21 y Spring Boot 4.2.0, con dominio de materiales, casos de uso y API REST de alta y consulta de aventureros. El almacenamiento actual es en memoria: los datos se pierden al reiniciar la aplicación.

## Stack previsto

- Java 21 LTS
- Spring Boot
- Maven
- PostgreSQL
- REST
- JUnit y Mockito
- Docker
- Integración de IA detrás de puertos hexagonales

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

## Verificación y empaquetado

```powershell
.\mvnw.cmd verify
java -jar target/idleinventory-0.0.1-SNAPSHOT.jar
```

En Linux / macOS, usa `./mvnw verify`. La prueba de integración arranca el servidor en un puerto aleatorio y comprueba la respuesta HTTP del endpoint de salud. Esta fase no requiere PostgreSQL.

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

`instance` identifica cada error y cambia en cada respuesta. El repositorio es compartido entre peticiones de una misma ejecución, sin persistencia entre reinicios. Los materiales todavía no tienen endpoints REST.
