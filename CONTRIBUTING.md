# Proceso de desarrollo

## Del issue a la integración

1. Define objetivo, contexto, alcance, exclusiones, criterios observables y validación. Revisa el texto antes de publicar el issue. No implementes sin número ni criterios. Resuelve detalles rutinarios dentro del alcance; acuerda cambios funcionales, arquitectónicos o estratégicos con el responsable del proyecto.
2. Sigue la [guía de continuidad](handbook/CONTINUITY.md). Preserva los cambios locales. Con las referencias actualizadas, crea la rama mediante `git switch --no-track -c feature/<numero>-<descripcion> origin/main`. Usa fix o perf si corresponde. No configures origin/main como upstream de trabajo.
3. Implementa solo lo acordado, mantén Java 21 y ejecuta las [comprobaciones pertinentes](handbook/TESTING.md). Documenta decisiones, alternativas y consecuencias sin atribuir motivos históricos no verificados.
4. Antes del commit y de publicar, revisa `git status -sb`, `git branch -vv`, `git diff --cached --name-status` y `git diff --cached --check`. Excluye secretos, notas privadas, descargas y artefactos. Usa `tipo: descripción (#numero)`. Los commits y la publicación corresponden al autor salvo delegación explícita.
5. Publica con `git push -u origin feature/<numero>-<descripcion>` adaptando el nombre a la rama real. Comprueba con `git branch -vv` que sigue a su homónima remota. No publiques directamente en main.
6. Abre la PR hacia main con la [plantilla](.github/pull_request_template.md). El responsable revisa e integra. Comprueba el merge y el cierre en GitHub antes de iniciar otro incremento. Con el árbol limpio, actualiza mediante `git switch main`, `git fetch origin` y `git merge --ff-only origin/main`. Si diverge, investiga sin reescribir historia.

## Planificación en GitHub

Usa una tarjeta por issue en el [tablero IdleInventory](https://github.com/users/Pauag99/projects/1). Busca el número antes de añadirlo: si ya está, mueve la tarjeta existente. Si falta, añade el issue del repositorio, no un borrador con el mismo título. El tablero requiere acceso; el alcance, las evidencias y el resultado deben poder consultarse en el issue y su PR.

### Clasificación

Al crear el issue, elige la plantilla de [incremento](.github/ISSUE_TEMPLATE/incremento.md) o [error](.github/ISSUE_TEMPLATE/error.md). Asigna a quien vaya a ejecutar el trabajo cuando lo asuma; una propuesta sin responsable puede permanecer en Backlog. Si el campo Type está disponible, utiliza Feature para capacidades nuevas, Bug para defectos y Task para mantenimiento o documentación.

| Dimensión | Criterio | Etiquetas |
| --- | --- | --- |
| Naturaleza | Elige la que describe el objetivo principal. | `enhancement`, `bug`, `documentation` |
| Área técnica | Añádela si identifica dónde se concentra el cambio. | `domain` para reglas de negocio |
| Funcionalidad o proceso | Identifica el ámbito que interesa filtrar. | `equipment` para piezas y equipamiento; `project-management` para planificación y seguimiento |

Ejemplo: una nueva regla de equipamiento lleva `enhancement`, `domain` y `equipment`. Actualizar el manual como parte de esa funcionalidad no requiere otra etiqueta. Reutiliza las [etiquetas existentes](https://github.com/Pauag99/IdleInventory/labels) antes de crear nuevas; no repitas el estado del tablero en una etiqueta.

### Estados y revisión

| Estado | Cuándo entra el issue | Acción |
| --- | --- | --- |
| Backlog | Se incorpora una propuesta. | Delimitar objetivo y exclusiones. |
| Ready | Alcance, criterios y validación acordados. | Confirmar responsable y entrega, si procede. |
| In progress | Comienza el trabajo en la rama del issue. | Incluir el número en la rama y en cada commit relacionado. |
| In review | Se abre la PR hacia main lista para revisión. | Enlazar con `Closes #<numero>` y aportar resultados. Si requiere cambios, volver a In progress. |
| Done | Se verifica la integración en main y el cierre del issue. | Comprobar la tarjeta y el progreso de la entrega. |

### Automatizaciones del tablero

| Workflow | Configuración esperada |
| --- | --- |
| Auto-add to project | Repositorio `Pauag99/IdleInventory`, filtro `is:issue is:open`. No incorpora PR como tarjetas adicionales. |
| Item added to project | Asignar Backlog al incorporar un elemento. |
| Pull request linked to issue | Mover el issue a In review al vincular la PR. Si aún es un borrador, mantenerlo en In progress. |
| Item closed | Mover el elemento cerrado a Done. |
| Pull request merged | Mover a Done la PR si tiene tarjeta propia. No sustituye a `Closes #<numero>`. |
| Item reopened | Devolver el elemento a Backlog para reevaluarlo. |
| Auto-close issue | Desactivado. Mover una tarjeta a Done no debe cerrar el issue. |

El responsable mueve la tarjeta a Ready y después a In progress. Al abrir la PR, comprueba que el issue sigue abierto y figura en In review. Tras la integración manual en main, verifica el cierre del issue y el paso a Done. Si una automatización no se ejecuta, corrige la tarjeta manualmente. Un cierre sin integración no acredita una entrega: documenta el motivo y exclúyelo del recuento de trabajo entregado.

### Entregas

Crea una [milestone](https://github.com/Pauag99/IdleInventory/milestones) cuando varios incrementos contribuyan a un resultado verificable. Describe el resultado y los criterios de cierre. Asocia los issues que lo implementan, sin duplicar sus PR en la misma entrega. Por ejemplo, [Sistema de equipamiento](https://github.com/Pauag99/IdleInventory/milestone/1) agrupa el recorrido desde el dominio hasta la web; la gestión general del repositorio queda fuera.

Tras cada integración, revisa los issues abiertos y cerrados. El porcentaje mide elementos cerrados, no esfuerzo ni cobertura. El responsable cierra la milestone cuando se ha validado el resultado completo y se han resuelto o replanificado explícitamente los pendientes.

## Mantenimiento del manual

El autor actualiza en la misma PR las referencias afectadas. El revisor contrasta cada afirmación con pruebas, código o mediciones y comprueba los enlaces desde un clon sin notas privadas.

| Si cambia… | Revisar |
| --- | --- |
| Una capacidad o su alcance | [Contexto](handbook/PROJECT_CONTEXT.md), [visión](handbook/PRODUCT_VISION.md) y [hoja de ruta](handbook/ROADMAP.md) |
| Una regla o respuesta observable | [Matriz](handbook/DOMAIN_RULES.md), [API](handbook/API_CONTRACTS.md) y [web](handbook/WEB.md) |
| Dependencias o almacenamiento | [Arquitectura](handbook/ARCHITECTURE.md), [ADR](handbook/decisions/README.md) y [PostgreSQL](handbook/POSTGRES.md) |
| Requisitos o comandos | [Arranque](README.md), [pruebas](handbook/TESTING.md) y [continuidad](handbook/CONTINUITY.md) |
