# IdleInventory

RPG idle web de gestión de inventario y equipamiento, construido como proyecto público de portfolio con Java 21 y Spring Boot. El juego es el contexto funcional; el objetivo principal es practicar diseño de software y sistemas backend mantenibles: arquitectura hexagonal, REST, PostgreSQL, concurrencia, idempotencia, integración de IA, procesos batch, medición de rendimiento y despliegue en nube.

## Primer alcance

Un aventurero dispone de un almacén. Puede recibir materiales y objetos de equipo, consultar su inventario y equipar o desequipar objetos. El sistema protege el stock, evita borrar objetos bloqueados y conserva la identidad de cada pieza de equipo.

El proyecto se desarrolla por fases y cada incremento se integra mediante issues y commits con intención clara.

## Estado

Base ejecutable con Java 21, Spring Boot 4.2.0 y un endpoint de salud. La implementación del inventario se incorporará progresivamente mediante issues y commits pequeños.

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