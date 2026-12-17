# Interfaz de escritorio

## Interfaz web de materiales

Abre `http://localhost:8080/` después de arrancar la aplicación. La página utiliza HTML, CSS y JavaScript, sin compilación frontend ni dependencias adicionales.

1. Pulsa **Generar UUID**, escribe un nombre y selecciona **Crear aventurero**. Para recuperar un aventurero de esta ejecución, introduce su UUID y pulsa **Cargar existente**.
2. El panel del almacén muestra el código y la cantidad de cada material con existencias, o un mensaje de inventario vacío.
3. Introduce el código exacto, una cantidad entera positiva y la operación para registrar una entrada o un consumo.
4. El inventario se actualiza tras una operación aceptada. **Actualizar** repite únicamente la consulta.

La cabecera y el aviso inferior muestran el modo de almacenamiento confirmado por el servidor. Con memoria, los datos se pierden al reiniciar; con PostgreSQL, se conservan. Guarda el UUID para cargar el aventurero posteriormente. Los materiales se muestran separados del inventario de equipo.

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

## Gestión de equipo en la web

El panel **Equipo** utiliza el aventurero activo y muestra por separado UUID, código exacto, estado de bloqueo y acciones. Al crear o cargar un aventurero se consultan materiales y equipo; el fallo de una consulta no impide la otra. Al cambiar de identidad se elimina inmediatamente el listado anterior.

Para añadir una pieza, introduce su UUID o pulsa **Generar UUID de pieza**, escribe el código y pulsa **Añadir pieza**. La página respeta mayúsculas y espacios del código. Cada fila permite bloquear o desbloquear. **Borrar** está deshabilitado para piezas mostradas como bloqueadas y solicita confirmación identificando la pieza; la API vuelve a comprobar el bloqueo antes de borrarla.

**Actualizar equipo** realiza únicamente un GET. Las operaciones aceptadas actualizan el listado; si el GET posterior falla se conserva el aviso de operación aceptada y se ofrece consultar de nuevo, sin repetirla. Los errores distinguen duplicados, piezas inexistentes, bloqueos y conflictos concurrentes.

Una respuesta desconocida de alta, bloqueo o borrado no provoca reenvíos automáticos. Ante un alta desconocida se conserva el UUID y aparece **Consultar alta pendiente**, que consulta ese UUID mediante GET aunque se hayan editado los campos. Una pieza encontrada no debe volver a crearse. Una consulta que no la encuentra no se presenta como confirmación de fallo del envío original. Las referencias a altas pendientes solo duran mientras la página permanece abierta.

Durante las peticiones se bloquean las operaciones y el cambio de aventurero. Un movimiento de materiales pendiente de resolver también bloquea las modificaciones de equipo, pero permite consultar. Se mantiene el reenvío idempotente de materiales; no se añade idempotencia para equipo.

Los códigos se renderizan como texto. La revisión de interfaz se centra en escritorio; no se incorpora adaptación móvil. Las comprobaciones de `node src/test/js/run-ui-checks.mjs` cubren materiales y equipo con DOM y red simulados, incluidos confirmación de borrado, errores, resultados desconocidos y bloqueos compartidos.

Los campos de código ofrecen sugerencias: ORE, WOOD y STONE para materiales; SWORD, SHIELD y HELMET para equipo. También admiten códigos escritos libremente. Son ejemplos de entrada, no un catálogo ni una restricción del servidor.
