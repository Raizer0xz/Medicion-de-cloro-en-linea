# Evidencias de la entrega por Wi-Fi

Verificación del 15 de diciembre de 2026, con datos ficticios y el proyecto
Compose de Omar. El equipo Windows conserva el firewall habilitado y limita
el ingreso a los puertos de la PWA y del certificado dentro del segmento Wi-Fi.

| Prueba | Resultado |
| --- | --- |
| Inicio de los servicios | MySQL 8.4, Spring Boot y Caddy arrancaron en un proyecto dedicado. El inicio se repitió con la misma base persistente y el esquema en modo `validate`. |
| Navegación HTTPS | La PWA y el certificado público respondieron HTTP 200. `actuator/health` devolvió `UP`. Se verificó la cadena TLS, la coincidencia de la huella de la raíz y el SAN con la IP del servidor Wi-Fi. El perfil de iPhone contiene únicamente esa CA pública. |
| Safari en iPhone físico | Omar confirmó que Safari abrió la aplicación y mostró «Servidor disponible» después de instalar la CA vigente. |
| Acceso a la API de administración | La cuenta ficticia de administración inició sesión por HTTPS con el rol `ADMINISTRADOR_PLATAFORMA`. La consulta de empresas devolvió HTTP 200. |
| Flujo Wi-Fi sin internet | Chrome probó el login vía Wi-Fi, guardó la medición sin red, conservó la cola al recargar y sincronizó al recuperar la conexión. |
| Correo y WhatsApp | Chrome verificó la entrada manual del destinatario, la vista previa, la confirmación y los enlaces que abren el canal elegido. La prueba no envió mensajes a terceros. |
| APK Wi-Fi | `assembleWifi` y `lintVitalWifi` terminaron. `apksigner` verificó la firma v2 y se comprobó el identificador `com.example.medicindecloroenlnea.omar.wifi`, separado de la instalación original. |

El Wi-Fi usa una CA local y el computador que ejecuta los servicios debe
seguir encendido. Quedan por comprobar el login administrativo en el iPhone,
el acceso en Android y tablet físicos, y la sincronización entre los tres
equipos. El [inicio local](../infra/eft/README-WiFi.md) describe los enlaces
que imprime el servidor y cómo recuperar las credenciales ficticias.
