# Verificación de conectividad y guardado sin internet

El 15 de diciembre de 2026 se ejecutó el ensayo con datos ficticios en una
pila local aislada de Caddy, Spring Boot y MySQL 8.4.13. La API y la PWA
usaron el mismo origen HTTPS. La prueba validó el certificado con la CA
efímera del ensayo.

| Caso | Resultado |
| --- | --- |
| PWA y API en el mismo origen | Se sirvieron la PWA, su manifiesto y el service worker. La comprobación `actuator/health` devolvió `UP`. |
| Login y CORS | Credenciales ficticias válidas aceptadas, clave incorrecta rechazada y ruta de mediciones protegida. Preflight permitido para el origen de QA y rechazado para un origen ajeno. |
| Persistencia en MySQL | El operario registró una medición. La segunda sesión la leyó después de reiniciar la API con la validación de esquema habilitada. MySQL confirmó que existía una sola fila para la medición. |
| PWA sin red | En Chrome con vista móvil, una cuenta autenticada guardó una medición y una foto con la conexión desactivada. Ambas conservaron su estado después de recargar sin conexión. |
| Respuesta perdida y reintento | Con la conexión restablecida, la PWA inició el envío automáticamente. El ensayo bloqueó la primera respuesta que ya había sido aceptada por Spring Boot. Al pulsar **Sincronizar ahora**, la PWA reutilizó la clave original y quedó una sola fila en MySQL. |

El indicador se basa en la disponibilidad real de la API y muestra la cola de
mediciones, las fotos guardadas en el dispositivo y la hora del último envío
confirmado. En iPhone la PWA reintenta mientras está activa y al volver a
abrirla con una sesión válida. Si Safari cerró la sesión o el token venció,
los datos en IndexedDB se conservan para la misma cuenta después de volver
a iniciar sesión. Las fotos siguen siendo locales hasta que exista un flujo
de transferencia autorizado para ese dato.

La ejecución del navegador fue local, con una vista móvil de Chrome. Quedan
pendientes Safari en iPhone y tablet físicos, el certificado público de Azure
y las pruebas por 4G, 5G y Wi-Fi con los computadores apagados.
