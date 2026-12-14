# PWA para iPhone y web

Cliente React + TypeScript que consume la API Spring Boot existente; nunca se conecta directamente a MariaDB.

## Desarrollo y configuración

```powershell
npm install
$env:VITE_API_BASE_URL = 'http://localhost:8080'
npm run dev
```

Para compilar producción, define la URL HTTPS real de Spring Boot y luego ejecuta:

```powershell
$env:VITE_API_BASE_URL = 'https://api.example.invalid'
npm run build
```

El build detiene la compilación si falta esa variable o no usa HTTPS; en QA local, `scripts/Start-LocalPwa.ps1` calcula la IP y configura la URL del backend. `env.example` contiene solo un marcador público; no guardes credenciales allí.

La rama de trabajo debe configurar el origen HTTPS permitido con `app.cors.allowed-origins` en el backend. No abras MariaDB al navegador.

## Experiencia incluida

- Identidad visual original para «Medición de cloro en línea», arte generado para este producto, icono adaptativo e interfaz adaptable con modo claro/oscuro persistente.
- Acceso/registro/recuperación mediante la API existente; JWT en `sessionStorage`, eliminado al cerrar sesión o responder 401.
- Panel derivado de las mediciones y límites reales de los puntos: conteos de hoy/7/30 días, promedio, extremos, desviación estándar poblacional, cumplimiento, comparación de estados y tendencia. Los filtros aplican por granja, punto y fecha. La marca de posible anomalía usa z-score y se activa solo desde ocho valores; es exploratoria, no un pronóstico.
- Historial y exportación CSV con escaping de campos y protección ante fórmulas de hoja de cálculo.
- CRUD autorizado por rol para las capacidades que expone la API, alertas/acciones correctivas, clima Open-Meteo, selector de cámara/galería, tema, caché de lectura y cola offline de nuevas mediciones en IndexedDB.
- Service Worker y manifiesto PWA con iconos de inicio.

La compilación registra el Service Worker en modo de actualización con aviso. La interfaz informa cuando hay una nueva versión y permite aplicarla; el flujo conserva IndexedDB y avisa si hay datos de formulario sin guardar. No es necesario reinstalar la PWA. La compilación de esta sesión verificó TypeScript, UTF-8 y Vite; no se realizó prueba física Safari/iPhone en esta sesión.

## Comprobación de autenticación en QA

En la sesión local actual, el bundle configurado contiene el origen API HTTPS de QA. Salud de API y lista pública de granjas devolvieron 200; login con credenciales inválidas devolvió 401; preflight CORS permitió el origen exacto del cliente. El flujo QA automatizado registró una cuenta sintética, inició sesión, consultó puntos/mediciones/alertas/perfil, recuperó la contraseña con el código autenticado y volvió a iniciar sesión; los endpoints del dashboard respondieron 200. La cuenta sintética permanece en MariaDB QA. No se modificaron cuentas ni mediciones existentes.

## Límites que no se deben presentar como implementados

El backend actual no expone carga protegida de fotos, coordenadas, QR, informes PDF, SSE/WebSocket, Web Push del servidor ni envío de email/WhatsApp. La foto solo se previsualiza localmente y los avisos web son locales. Sin conexión se puede encolar una medición nueva y leer el snapshot cacheado; no se ofrecen operaciones offline de edición/borrado. La instalación y notificaciones en iOS dependen de Safari, HTTPS y versión del sistema. La sincronización física simultánea debe validarse con dispositivos y API de QA.

No hay pruebas unitarias de componentes configuradas aún; `npm run build` valida TypeScript y el bundle, no sustituye pruebas de navegador ni de API.

## HTTPS local

Las pruebas LAN usan una CA de prueba de 30 días, instalada solo en CurrentUser de Windows, clave privada no exportable y artefactos bajo `pwa/.local-certs` excluidos de Git. La huella raíz registrada es `90970070D436EC6DEEB83C94CE86F5FF73A0E57354BB96345F7C6B270FC58F3F`; no regeneres la CA activa.

1. PC e iPhone deben estar en la misma Wi-Fi. Confirma que la IPv4 del PC coincide con el SAN del certificado y con la configuración local actual antes de iniciar servicios.
2. Desde esta carpeta abre dos terminales: inicia API QA con `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Start-LocalApi.ps1`; inicia PWA con `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Start-LocalPwa.ps1`. Estos scripts usan el contenedor QA preexistente y la IP local configurada; no publiques puertos ni abras el router.
3. En iPhone Safari abre `https://<IPv4-del-PC>:4173`, inicia sesión y usa **Compartir > Añadir a pantalla de inicio**. Si Safari indica que la CA no es confiable, comprueba huella y perfil instalado; no omitas la validación del certificado.

Si cambia la dirección Wi‑Fi, emite un nuevo certificado para esa IPv4 con la CA
vigente. Usa un directorio separado para cada red. Desde `pwa/`:

```powershell
$cert = Join-Path (Get-Location) '.local-certs/red-nueva'
.\scripts\New-LocalHttpsCertificate.ps1 -ReuseAuthority -CertificateDirectory $cert
.\scripts\Start-LocalApi.ps1 -CertificateDirectory $cert -NoDemoSeed
# En otra terminal, con el mismo valor de $cert:
.\scripts\Start-LocalPwa.ps1 -CertificateDirectory $cert -IsolatedOutput
```

La salida separada permite conservar cualquier preview de otra red. La opción
`-NoDemoSeed` mantiene la base QA existente sin cargar datos iniciales.
4. Para Android QA, compila debug con `-PAPI_BASE_URL=https://<IPv4-del-PC>:8443/`; la confianza de CA de usuario solo aplica a debug, no a release.
5. Para validar sincronización, con datos ficticios registra en un dispositivo, actualiza el historial en el otro y compara hora/valor/ID; luego realiza el sentido inverso. El build por sí solo no demuestra esta prueba física.

Al retirar la prueba, detén cada servidor con Ctrl+C; elimina el perfil de CA instalado en iPhone desde **Ajustes > General > VPN y gestión de dispositivos**, retira la credencial de usuario en Android y ejecuta primero `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Remove-LocalHttpsCertificate.ps1 -WhatIf`. Revisa el alcance y luego ejecuta el script sin `-WhatIf`. No borres certificados fuera de los artefactos enumerados por ese script.
