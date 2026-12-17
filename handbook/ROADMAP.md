# Hoja de ruta

La [base disponible](PROJECT_CONTEXT.md) cubre inventario manual, persistencia opcional, control optimista e idempotencia de movimientos. Las siguientes etapas son líneas de evolución, no compromisos de entrega ni funcionalidades disponibles.

| Horizonte | Resultado buscado | Decisión o evidencia previa |
| --- | --- | --- |
| Equipo | Llevar el equipamiento a persistencia, casos de uso, API e interfaz; evaluar operaciones masivas. | Conservar las [reglas de ranuras](DOMAIN_RULES.md) y definir la migración de piezas sin clasificar. |
| Escala | Medir lecturas y escrituras con inventarios grandes. | Registrar carga, latencia y planes de consulta antes de decidir índices o paginación. |
| Progresión idle | Zonas, expediciones y recogida única de recompensas. | Definir duración, dificultad y comportamiento ante solicitudes simultáneas. |
| Botín y mejoras | Diferenciar piezas por rareza, estadísticas y coste de mejora. | Acordar cómo se consumen recursos y evoluciona la identidad de la pieza. |
| Análisis | Evaluar recomendaciones explicables y procesamiento por lotes. | Aislar el proveedor tras un puerto y validar con un sustituto determinista. |
| Economía y operación | Explorar subastas y despliegue en nube. | Resolver reservas y consistencia de compraventa; definir secretos y observabilidad para el despliegue. |

Al integrar una capacidad, actualiza el contexto y retira o acota la previsión. El alcance concreto se acuerda en un issue antes de implementar.
