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


## Interfaz y sincronización verificada (15-12-2026)

- La PWA conserva colores, fotografía principal, mapas y formularios existentes. En el panel de operario se destacó la acción de nueva medición y se añadieron accesos directos a mapa, registros y compartir. Los campos de temperatura, humedad, instrumento, método, observaciones y GPS quedaron en un grupo desplegable; el punto, tipo y nivel obligatorio permanecen visibles y con sus validaciones.
- La API de producción de la PWA usa el mismo origen HTTPS, por lo que el JavaScript no lleva una IP fija. El servicio disponible actualmente está en `https://192.168.1.19:18443/`. El APK Android todavía tiene la URL fijada al compilarse.
- `npm run build` terminó correctamente. Chrome con viewport móvil de 390×844 verificó login sintético, formulario, guardado offline, persistencia tras recarga, sincronización automática al reconectar e indicador de último envío. El mismo recorrido preparó vistas previas por correo y WhatsApp con destinatario manual; no envió mensajes.
- Durante la comprobación se encontró y corrigió una condición que marcaba como no disponible una API HTTPS del mismo origen. El recorrido posterior confirmó una medición recibida y cero pendientes en esa sesión aislada.

## Alcance que sigue pendiente

La prueba anterior es de navegador automatizado en una ventana móvil, no una prueba física nueva en iPhone, Android o tablet. El perfil actual no permite a cada usuario cambiar correo, contraseña, teléfono, foto ni preferencias de notificación. La PWA conserva fotos localmente, pero no ofrece reemplazo ni eliminación sincronizada; no se identificó ni eliminó ninguna foto del iPhone. Los destinatarios no se guardan en un directorio configurable y SMTP/WhatsApp Business no están integrados. Tampoco se probaron Duoc UC, Wi-Fi distinto ni Compartir Internet desde iPhone, ni se generó QR dinámico. El APK mantiene la URL del Wi-Fi actual. Estas funciones no deben marcarse como finalizadas.


**Cambio de IP:** la API PWA ahora usa el mismo origen HTTPS, pero IndexedDB está aislada por origen del navegador. Una dirección IP nueva crea otro origen y no muestra los pendientes guardados bajo la IP anterior. No cambiar de URL con registros pendientes; mantener cero pendientes antes de cambiar la red. La migración entre orígenes no está implementada ni probada.
