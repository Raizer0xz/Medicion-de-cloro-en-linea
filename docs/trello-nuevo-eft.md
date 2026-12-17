# Nuevo tablero de Medición de Cloro en Línea

Preparación para un tablero nuevo en el espacio de Omar. Las etapas agrupan los trabajos según el historial visible. La fecha de un commit acredita el registro en Git. La pauta y el docente determinan a qué evaluación corresponde cada evidencia.

## Actividades verificadas

| Etapa | Tarjeta | Aporte acreditado | Evidencia |
| --- | --- | --- | --- |
| Evaluación 1 | Crear y estructurar el proyecto Android | Omar | [Estructura inicial](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/42d7511) |
| Evaluación 1 | Modelar el dominio y adaptar Puntos a distintos tamaños | Bastián | [Modelos y repositorio](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/7b48e82), [pantalla adaptable](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/07331ff) |
| Evaluación 2 | Navegar entre el acceso, registro y resumen | Bastián | [Inicio y navegación](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/361c4ef), [flujo de registro](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/fcdca85) |
| Evaluación 2 | Incorporar retroalimentación y corregir la sesión | Omar | [Retroalimentación](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/cb35f3e), [sesión](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/4515972) |
| Evaluación 3 | Cámara, galería y persistencia Room | Omar | [Cámara y galería](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/6a431db), [pruebas](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/1cd248b), [CRUD y migración](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/1f1e4ee) |
| Evaluación 3 | Implementar el flujo esencial de cloro | Bastián | [Flujo esencial](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/ace2b68) |
| Evaluación 4 | Crear la API Spring Boot y el flujo de usuarios y mediciones | Bastián | [Proyecto API](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/358797e), [autenticación](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/0300ac4), [mediciones](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/600ff30) |
| Evaluación 4 | Conectar Android con la API | Equipo | [Bastián, Retrofit y sincronización](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/35549c1), [Omar, validaciones de solicitudes](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/bdabe61) |
| Evaluación 5 | Verificar sincronización, historial y alertas Android | Bastián | [Edición y sincronización](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/45f8a10), [suite instrumentada](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/cc68501), [historial y cambios pendientes](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/a525085) |
| Evaluación 5 | Preparar firma de evaluación y pruebas del backend | Omar | [APK USB](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/65f4900), [pruebas API](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/88baed7) |
| Transversal | Presentar PWA, formularios, filtros y acceso a granjas | Omar | [PWA](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/f6fddb9), [API y migraciones](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/657504f) |
| Transversal | Preparar entrega, APK y guías de defensa | Omar | [Evidencias de entrega](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/f254576), [resultados](resultados-eft.md) |
| Transversal | Verificar continuidad del esquema MySQL | Omar | [Verificación local](resultados-eft.md#verificación-de-compatibilidad-mysql). Ambos backends validaron la copia, conservaron el historial y se verificó el reintento de una acción. Cambios locales para revisión. |

## Trabajo técnico de cierre

| Tarjeta | Responsable propuesto | Criterio para cerrarla |
| --- | --- | --- |
| Validar restauración del respaldo autorizado | Omar | Restaurar el respaldo real en QA cuando se autorice, registrar conteos y relaciones, y confirmar acceso por rol y granja. |
| Preparar HTTPS y release Android con la URL definitiva | Omar | Despliegue autorizado, DNS y TLS públicos comprobados, APK instalado y firma y SHA-256 registrados. |
| Repetir instrumentadas Android | Omar | Reporte de la suite completa con dispositivo, fecha, resultado y commit. |
| Comprobar sincronización entre Android, iPhone y tablet | Omar, con revisión del equipo | Crear mediciones identificables en la base de evaluación y verificar lectura cruzada por 4G, 5G y Wi‑Fi con los equipos locales apagados. |
| Revisar en conjunto cambios de Android y preparar defensa | Omar y Bastián | Revisar las diferencias de contrato y almacenamiento mediante enlaces de solo lectura. Cada integrante ensaya su propio cambio en vivo y ejecuta una prueba real. |

## Rúbrica para las tarjetas de defensa

| Tarjeta de seguimiento | Indicadores | Evidencia o demostración |
| --- | --- | --- |
| Validaciones, persistencia y arquitectura | IE1.3.1, IE2.3.1, IE2.3.2 | Mostrar un error controlado, guardar y recuperar un registro con Room y explicar el recorrido entre ViewModel, repositorio y DAO. |
| Recurso nativo y navegación Android | IE2.4.1, IE2.4.2, IE3.1.1 | Demostrar cámara o galería, ajustar en vivo su presentación o carga y recorrer los formularios. |
| API REST, nuevo formulario y cambio completo | IE3.1.2, IE3.1.3, IE3.1.4 | Trazar una solicitud hasta el controlador y la base, crear un formulario en vivo y verificar un cambio en Android, API y MySQL. |
| Pruebas y firma | IE3.2.1, IE3.2.2, IE3.3.1 | Explicar una prueba, ejecutarla con datos ficticios y comprobar la firma y el SHA-256 del APK. |
| Participación del equipo | IE3.3.2 | Vincular contribuciones individuales y colaborativas con los commits y las tarjetas correspondientes. |

Usar el [informe de rúbrica](../INFORME_RUBRICA.md) para el estado de cada
indicador y los [ejercicios en vivo](../EJERCICIOS_EN_VIVO.md) para el ensayo.
Antes de crear una tarjeta, comparar el título, la evaluación y los enlaces de
evidencia con las tarjetas existentes en el tablero nuevo.

El tablero nuevo requiere una sesión con acciones de Trello y acceso al espacio
autorizado de Omar. Usar las cuentas administradoras de Omar y Bastián que ya
figuran en el tablero y asignar tarjetas según las evidencias. Las tareas abiertas
se mantienen separadas de las actividades con evidencia histórica.
