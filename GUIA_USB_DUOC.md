# Arranque USB de la entrega conjunta EFT — Omar Piña y Bastián Flores

Adaptación de la guía de Bastián en [kit-eft](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/blob/kit-eft/GUIA_USB_DUOC.md), para la rama común `entrega/final-equipo-eft`. Su ZIP histórico no representa los últimos cambios de Room, reintentos ni pruebas PWA. No entregarlo como versión final sin regenerarlo.

## Preparación

1. Clonar Android/PWA y backend desde la rama común en dos carpetas nuevas. No usar las ramas `entrega/original-pc`, que conservan una configuración anterior con MariaDB.
2. En la copia Android, ejecutar `powershell -File .\tools\Verificar-Entrega-Equipo.ps1 -Backend <carpeta-backend> -Instrumentadas` con un único emulador. Requiere JDK 21, SDK Android 37, Node 24 y Git. El script prueba H2 en memoria; no escribe en MySQL.
3. En un esquema MySQL 8.4 de examen vacío y autorizado, configurar la API siguiendo el README del backend. Confirmar motor real con `SELECT VERSION();` (XAMPP puede arrancar MariaDB aunque el botón diga MySQL).
4. Arrancar la API y comprobar `http://127.0.0.1:8080/actuator/health` y Swagger en `http://127.0.0.1:8080/swagger-ui/index.html`. No reutilizar la base histórica para altas ficticias.

## Android físico por USB

Conectar un solo teléfono Android con depuración USB autorizada. En PowerShell:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb reverse tcp:8080 tcp:8080
& $adb reverse --list
.\gradlew.bat :app:assembleDebug "-PAPI_BASE_URL=http://127.0.0.1:8080/" "-PQA_APPLICATION_ID_SUFFIX=.qa.equipo"
```

Abrir la copia común en Android Studio y usar la misma configuración o instalar el APK debug generado de la copia de QA. No desinstalar una versión anterior que tenga datos locales.
Entrar con una cuenta de examen autorizada, sin modo demostración; recorrer las opciones por rol, consultar y crear una medición ficticia, consultar el historial, confirmar persistencia en servidor y comprobar captura de cámara/galería. Documentar cada resultado real.

## Kit final y Wi-Fi

El kit de Bastián contiene scripts y binarios históricos preservados en su rama. Para crear el kit definitivo:

- empaquetar las fuentes de ambos repositorios en los SHA finales verificados;
- usar el JAR generado por Maven verify de esa versión;
- generar los APK USB y Wi-Fi conforme a la configuración de firma autorizada, sin exportar ni subir el keystore ni claves;
- conservar la URL HTTPS y la CA pública propias del entorno Wi-Fi; verificar firma y SHA-256 del APK con `apksigner verify --verbose --print-certs` y `Get-FileHash -Algorithm SHA256`;
- ejecutar el flujo físico en Android, iPhone/Safari y tablet; comprobar el mismo ID de medición, cola sin duplicados y permisos por rol.

La compilación debug para USB no sustituye un release firmado. Ni el ZIP histórico ni el APK Wi-Fi de la rama de Omar se califican como nuevos artefactos de esta rama hasta regenerarlos y verificarlos.
