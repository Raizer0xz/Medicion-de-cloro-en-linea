# PWA para pruebas en iPhone

La PWA usa el backend Spring Boot existente. No conecta directamente a MariaDB. Requiere que el backend permita el origen HTTPS del frontend mediante `app.cors.allowed-origins`.

El icono de pantalla de inicio se distribuye en PNG de 180, 192 y 512 px, junto con el vector SVG.

## Funciones conectadas

Login, registro de Operario/Auditor, actualización de perfil, puntos e historial, alta/edición de mediciones, borrado autorizado para Jefatura, alertas, registro de acciones y cierre por roles autorizados, recuperación mediante código emitido por el administrador, entrada de cámara/galería y clima Open-Meteo. El JWT se guarda en `sessionStorage` y se descarta al cerrar sesión o recibir HTTP 401.

Las nuevas mediciones se guardan en IndexedDB cuando el navegador está sin conexión. Al volver la conexión se reenvían con la clave local como `Idempotency-Key`. El historial se conserva en caché local de lectura. Una foto se previsualiza localmente, ya que el backend no tiene endpoint de carga. Las notificaciones son avisos locales solicitados por el usuario, no push remoto del servidor.

## Build

```powershell
npm install
npm run build
npm audit
```

La instalación auditada reportó cero vulnerabilidades. Build Tools y plugins se mantienen como dependencias de desarrollo. El override de `glob` fija `14.0.6` para Workbox y elimina los avisos transitivos sin una actualización forzada de versión mayor.

## HTTPS local sin publicar

El script `scripts/New-LocalHttpsCertificate.ps1` crea una CA y certificado servidor con vigencia de 30 días para la IPv4 LAN. La clave privada de la CA se genera como **no exportable** y permanece en `Cert:\CurrentUser\My`; solo se exporta el certificado público de CA. El certificado servidor y su PFX tienen clave propia exportable porque Spring/Vite la necesitan para TLS. Todos los archivos se guardan bajo `pwa/.local-certs`, que `git check-ignore` confirma excluida de Git. La contraseña aleatoria del PFX se protege con DPAPI para la cuenta actual de Windows.

1. Conecta el PC y ambos teléfonos a la misma Wi-Fi. La sesión preparada actualmente usa `172.20.10.2`; verifica la IP y que coincida con el SAN/huella de la CA antes de cada sesión.
2. La CA local de prueba ya está creada e instalada solo en el almacén `CurrentUser` de Windows. Expira el **12 de enero de 2027**. Su SHA-256 es `90970070D436EC6DEEB83C94CE86F5FF73A0E57354BB96345F7C6B270FC58F3F`. La clave privada RSA de la CA tiene política `None` (no exportable). No vuelvas a ejecutar el generador mientras existan estos artefactos.
3. Desde Safari en iPhone o Chrome en Android, descarga únicamente el certificado público en `http://172.20.10.2:8765/cloro-pwa-root-30d.cer`. Comprueba la huella SHA-256 anterior si el dispositivo ofrece inspección de certificado. El servicio de descarga está ligado solo a `172.20.10.2` y sirve exclusivamente ese `.cer`; no contiene PFX ni archivos DPAPI.
4. En iPhone, instala el perfil descargado desde **Ajustes > Perfil descargado > Instalar**. Luego ve a **Ajustes > General > Información > Ajustes de confianza de certificados** y activa la confianza completa para la CA local. Apple requiere habilitar manualmente esa confianza para perfiles instalados de forma manual ([instrucciones oficiales](https://support.apple.com/en-ie/102390)).
5. En Android, abre **Ajustes > Seguridad y privacidad > Más ajustes de seguridad > Cifrado y credenciales > Instalar un certificado > Certificado de CA** (el nombre puede variar por fabricante), elige el `.cer` descargado y confirma el PIN. El APK de prueba debe ser debug; su configuración de red confía en CA de usuario. La release no contiene esa configuración.
6. Para volver a iniciar API y PWA localmente, detén primero cualquier instancia activa. Desde la carpeta `pwa`, ejecuta `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Start-LocalApi.ps1`, que utiliza solo el contenedor QA `cloro-mariadb-eft-qa-20261213` en `127.0.0.1:3308`, crea un JWT secreto efímero y liga Spring únicamente a la IP Wi-Fi en HTTPS/8443. En otra ventana ejecuta `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Start-LocalPwa.ps1`, que liga Vite a la misma IP en HTTPS/4173. Ambos scripts recortan el salto de línea del DPAPI sin mostrar su contenido. El servicio PWA no usa `--host 0.0.0.0`.
7. En Safari abre `https://172.20.10.2:4173`, inicia sesión y usa **Compartir > Añadir a pantalla de inicio**.
8. Para que Android físico use el mismo backend, desde la raíz Android compila debug con:

   ```powershell
   .\gradlew.bat :app:assembleDebug -PAPI_BASE_URL=https://172.20.10.2:8443/
   ```

   Instala `app/build/outputs/apk/debug/app-debug.apk` en el teléfono. Este parámetro solo se usa en esa tarea de debug; no lo guardes como propiedad global ni compiles release con él.
9. En ambos dispositivos inicia sesión con el mismo usuario de prueba y abre el mismo punto autorizado. Crea una medición ficticia en PWA, actualiza el historial en Android y confirma el ID/hora/valor; después registra otra desde Android y actualiza la PWA. Prueba edición/eliminación solo si el rol tiene permiso. La sesión local actual ya respondió 200 en health/PWA y CORS; la sincronización física aún requiere que la ejecutes.

La app queda accesible solo por la interfaz Wi-Fi mientras el PC esté encendido y ambos teléfonos estén en la misma Wi-Fi. Los listeners verificados son `172.20.10.2:8443`, `172.20.10.2:4173` y `172.20.10.2:8765`; ninguno escucha en `0.0.0.0`. No abras puertos en el router ni publiques el backend. Si cambia la IP DHCP, detén los servicios, retira los certificados y genera una nueva CA/certificado.

Si Windows Firewall pregunta por Node o Python, permite solo redes privadas y confirma que el proceso escuche únicamente en la IPv4 Wi-Fi. No crees reglas públicas ni reenvíes estos puertos en el router.

## Retirar certificados al cerrar las pruebas

Cuando terminen las pruebas: (1) detén los procesos de API, PWA y descarga de CA con Ctrl+C en las sesiones que los iniciaron; (2) quita el perfil de CA en iPhone mediante **Ajustes > General > VPN y gestión de dispositivos**, y desactiva la confianza; (3) elimina la CA de usuario en Android desde **Cifrado y credenciales > Credenciales de usuario**; (4) desde `pwa`, revisa primero `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Remove-LocalHttpsCertificate.ps1 -WhatIf`; (5) después ejecútalo sin `-WhatIf` y confirma. El script retira solo certificados con las huellas del manifiesto de 30 días y sus cuatro archivos exactos. No uses `-RemoveLegacyArtifacts` salvo que decidas retirar también los tres archivos heredados antiguos. No borra contenedores, bases ni otros certificados.

## Límites verificados

El build de producción compila. PWA/health HTTPS y CORS respondieron 200 en la IP LAN y los listeners quedaron ligados solo a Wi-Fi. En la rama `feat/omar-ios-pwa`, Omar Piña registró los commits `e1fe397` (PWA compatible con iPhone) y `4bbd38d` (HTTPS local). Omar comprobó en un iPhone físico el inicio de sesión y la visualización del panel. No se declaran verificadas la instalación desde pantalla de inicio, CRUD completo, sincronización con Android, modo offline, cámara/galería ni notificaciones en iOS; esas pruebas siguen pendientes. El endpoint no ofrece carga de fotos ni push remoto, así que esas capacidades quedan locales al navegador. La recuperación requiere un código válido emitido por el backend.
