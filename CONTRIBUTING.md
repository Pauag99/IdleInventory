# Proceso de desarrollo

## Del issue a la integración

1. Define objetivo, contexto, alcance, exclusiones, criterios observables y validación. Revisa el texto antes de publicar el issue. No implementes sin número ni criterios. Resuelve detalles rutinarios dentro del alcance; acuerda cambios funcionales, arquitectónicos o estratégicos con el responsable del proyecto.
2. Sigue la [guía de continuidad](handbook/CONTINUITY.md). Preserva los cambios locales. Con las referencias actualizadas, crea la rama mediante `git switch --no-track -c feature/<numero>-<descripcion> origin/main`. Usa fix o perf si corresponde. No configures origin/main como upstream de trabajo.
3. Implementa solo lo acordado, mantén Java 21 y ejecuta las [comprobaciones pertinentes](handbook/TESTING.md). Documenta decisiones, alternativas y consecuencias sin atribuir motivos históricos no verificados.
4. Antes del commit y de publicar, revisa `git status -sb`, `git branch -vv`, `git diff --cached --name-status` y `git diff --cached --check`. Excluye secretos, notas privadas, descargas y artefactos. Usa `tipo: descripción (#numero)`. Los commits y la publicación corresponden al autor salvo delegación explícita.
5. Publica con `git push -u origin feature/<numero>-<descripcion>` adaptando el nombre a la rama real. Comprueba con `git branch -vv` que sigue a su homónima remota. No publiques directamente en main.
6. Abre la PR hacia main con la [plantilla](.github/pull_request_template.md). El responsable revisa e integra. Comprueba el merge y el cierre en GitHub antes de iniciar otro incremento. Con el árbol limpio, actualiza mediante `git switch main`, `git fetch origin` y `git merge --ff-only origin/main`. Si diverge, investiga sin reescribir historia.

## Mantenimiento del manual

El autor actualiza en la misma PR las referencias afectadas. El revisor contrasta cada afirmación con pruebas, código o mediciones y comprueba los enlaces desde un clon sin notas privadas.

| Si cambia… | Revisar |
| --- | --- |
| Una capacidad o su alcance | [Contexto](handbook/PROJECT_CONTEXT.md), [visión](handbook/PRODUCT_VISION.md) y [hoja de ruta](handbook/ROADMAP.md) |
| Una regla o respuesta observable | [Matriz](handbook/DOMAIN_RULES.md), [API](handbook/API_CONTRACTS.md) y [web](handbook/WEB.md) |
| Dependencias o almacenamiento | [Arquitectura](handbook/ARCHITECTURE.md), [ADR](handbook/decisions/README.md) y [PostgreSQL](handbook/POSTGRES.md) |
| Requisitos o comandos | [Arranque](README.md), [pruebas](handbook/TESTING.md) y [continuidad](handbook/CONTINUITY.md) |
