# Incorporación y recuperación de contexto

## Primera ejecución desde un clon limpio

1. Desde la raíz, lee el [README](../README.md) y la [guía de contribución](../CONTRIBUTING.md). No se necesitan notas privadas, credenciales ni una base de datos para el modo en memoria.
2. Comprueba JDK 21 y ejecuta la [verificación base](TESTING.md). Arranca el JAR y comprueba la salud. Si el puerto 8080 está ocupado, usa `--server.port=8081` y ajusta las URL.
3. Sigue el ejemplo de [aventureros y materiales](API_CONTRACTS.md). Comprueba que la repetición devuelve 5 y una lectura posterior devuelve 2. Localiza la prueba de idempotencia desde la [matriz](DOMAIN_RULES.md).
4. Comprueba que puedes explicar qué ocurre al reiniciar cada perfil desde las [decisiones](decisions/README.md). Si un paso requiere información no versionada, registra la carencia.

## Al retomar trabajo

Consulta el [tablero](https://github.com/users/Pauag99/projects/1) y las [milestones](https://github.com/Pauag99/IdleInventory/milestones). Localiza la tarjeta por repositorio y número, comprueba responsable, tipo, etiquetas y entrega, y contrasta su estado con la rama, el issue y la PR según las [convenciones](../CONTRIBUTING.md#planificación-en-github). Si no tienes acceso al tablero, recupera el trabajo desde Git y GitHub e indica qué estado queda sin verificar.

- Lee las instrucciones aplicables, el [contexto](PROJECT_CONTEXT.md), la [visión](PRODUCT_VISION.md) y los ADR vigentes. Separa las previsiones de los comportamientos probados.
- Ejecuta `git status -sb`, `git branch -vv`, `git fetch origin` y `git log -5 --oneline origin/main`. Revisa `git diff`, `git diff --cached` y `git diff --stat origin/main...HEAD`. La última comparación no incluye cambios sin commit.
- Contrasta [issues](https://github.com/Pauag99/IdleInventory/issues) y [PR](https://github.com/Pauag99/IdleInventory/pulls), incluidas las últimas integradas. Lee alcance, criterios y revisiones. No deduzcas un cierre a partir del nombre de rama ni un merge de un commit local.
- Sigue una operación afectada desde la API hasta su prueba y adaptador. Si la documentación contradice al código, indica el comportamiento observado y el esperado por separado. Consulta antes de alterar un requisito o una decisión aceptada.
- Resume **base y rama, cambios pendientes, issue y PR, evidencia, discrepancias y siguiente paso**. Si falta acceso remoto o no se ejecutó una prueba, indícalo. No fijes datos transitorios en el manual.
