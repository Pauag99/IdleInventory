# IdleInventory

RPG idle web de gestión de inventario y equipamiento, construido como proyecto público de portfolio con Java 21 y Spring Boot. El juego es el contexto funcional; el objetivo principal es practicar diseño de software y sistemas backend mantenibles: arquitectura hexagonal, REST, PostgreSQL, concurrencia, idempotencia, integración de IA, procesos batch, medición de rendimiento y despliegue en nube.

## Primer alcance

Un aventurero dispone de un almacén. Puede recibir materiales y objetos de equipo, consultar su inventario y equipar o desequipar objetos. El sistema protege el stock, evita borrar objetos bloqueados y conserva la identidad de cada pieza de equipo.

El proyecto se desarrolla por fases y cada incremento se integra mediante issues y commits con intención clara.

## Estado

El proyecto se encuentra en la fase de definición funcional y arquitectura. La implementación se incorporará progresivamente mediante issues y commits pequeños.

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
