# Inicio de Cloro por Wi-Fi

Cloro comparte una sola API Spring Boot y una base MySQL en el computador de
Omar. El proyecto Compose `cloro-wifi-omar` usa un volumen propio. Caddy
sirve la PWA y la API en el mismo origen HTTPS. Los puertos de MySQL y
Spring Boot quedan dentro de las redes de Compose.

1. Inicia Docker Desktop. Compila el JAR de la copia del backend de Omar y
   ejecuta `npm ci` en la carpeta `pwa` al preparar el equipo por primera vez.
2. Ejecuta `Iniciar-Cloro-WiFi.cmd` si ya están configurados los reenvíos
   Wi-Fi en Windows. Esta opción usa los reenvíos TCP `18443 → 28443` y
   `18765 → 28765`. En un equipo donde Docker tiene permitido escuchar en la
   interfaz Wi-Fi, ejecuta `Start-LocalWifi.ps1` directamente.
3. Abre la URL que muestra el inicio. La PWA y la API comparten el puerto
   `18443`. El puerto `18765` sirve los archivos públicos de la CA local.
4. En Safari, descarga `cloro-wifi.mobileconfig` desde el enlace que muestra
   el inicio. Instálalo en **Ajustes → General → VPN y gestión de dispositivos**.
   Activa la confianza de esa raíz en **Ajustes → General → Información →
   Ajustes de confianza de certificados**. El nombre del perfil y la huella
   permiten identificarla si hay otros certificados de desarrollo instalados.
   [Instrucciones de Apple](https://support.apple.com/es-es/102390)
5. Ejecuta `Show-WifiAccess.ps1` en el computador de Omar para ver el acceso
   de operario con datos ficticios. La clave se recupera con DPAPI desde la
   cuenta de Windows que inició el entorno. Se usa solo para evaluar el flujo.
   Usa `Show-WifiAccess.ps1 -Administrador` para la cuenta de administración
   ficticia de esta misma base.

El APK firmado Wi-Fi usa un identificador de paquete separado y contiene la
CA pública del entorno. Descárgalo por la URL HTTPS cuando esté disponible.
La aplicación y el navegador dependen de la IP que tiene el computador en la
red Wi-Fi. Conviene conservar esa IP durante las pruebas entre dispositivos.

Si no se abre el enlace, comprobar primero la descarga por HTTP del perfil.
Si ese puerto tampoco responde, comprobar que el teléfono y el computador
estén en la misma subred y que el router permita comunicación entre clientes.
Las reglas de Windows se limitan a ambos puertos TCP en la interfaz Wi-Fi y
a las direcciones del segmento local. El firewall sigue activo.
