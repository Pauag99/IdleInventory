# Visión de producto

El objetivo es que un jugador pueda decidir qué recursos gastar y qué piezas conservar para preparar a su aventurero. Un material se gestiona por cantidad; dos piezas con el mismo código pueden tener destinos distintos.

## Criterios de producto

- Mostrar el saldo disponible sin confundirlo con el resultado histórico de un movimiento.
- Proteger piezas elegidas por el jugador y distinguir una acción rechazada de una acción sin respuesta confirmada.
- Permitir recuperar el inventario por UUID e indicar cuándo los datos son temporales.
- Mantener las reglas en el servidor para que la web y otros clientes observen las mismas restricciones.

Hoy la gestión es manual. Bloquear protege frente al borrado, no equipa una pieza. Las sugerencias de códigos no son un catálogo. Consulta el [estado actual](PROJECT_CONTEXT.md) y la [evolución prevista](ROADMAP.md).
