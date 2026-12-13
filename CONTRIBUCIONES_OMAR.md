# Aportes de Omar Piña

Autor de los commits PWA: Omar Piña <oma.pina@duocuc.cl>. Rama: `feat/omar-ios-pwa`. La identidad global no se modificó y el historial/aportes originales de Bastián se conservaron.

## Backend, rama `feat/omar-correcciones-eft`

- Archivo: `src/main/java/com/example/medicion_cloro_api/config/SecurityConfig.java`.
- Cambio: lista explícita de orígenes CORS, métodos/headers para REST y activación del soporte CORS de Spring Security.
- Pruebas: `mvnw verify` aprobado con 18 pruebas y JaCoCo; preflight local HTTP 200. En 13-12-2026, MariaDB 11.4.14 independiente y Spring Boot completaron registro/login JWT, lectura, alta/reintento idempotente/actualización e historial de mediciones; se comprobaron validación 400 y permisos 401/403. Migración aplicada dos veces sobre esquema legado ficticio preservando su fila. Logs conservados en `.qa-backend`.
- Commit propuesto: `feat(api): configura CORS para orígenes autorizados de la PWA`.

## PWA, rama `feat/omar-ios-pwa`

- `pwa/src/App.tsx`: autenticación/registro/recuperación por código, rol, CRUD de puntos para Jefatura, mediciones, historial, alertas/acciones, perfil, cámara/galería local, clima, notificaciones locales y sincronización offline de mediciones con IndexedDB e idempotencia.
- `pwa/vite.config.ts`: manifest/service worker, puertos LAN y HTTPS opcional mediante PFX local.
- `pwa/scripts/New-LocalHttpsCertificate.ps1`: autoridad/certificado de pruebas; archivos privados quedan en `.local-certs`, ignorado por Git.
- `pwa/scripts/Start-LocalApi.ps1`, `Start-LocalPwa.ps1`: corregido el trim DPAPI y limitado el host a la IPv4 Wi-Fi. `pwa/package.json` ya no fuerza `0.0.0.0`; el servicio de descarga entrega únicamente el certificado público.
- `pwa/scripts/Remove-LocalHttpsCertificate.ps1`: retiro selectivo por huella del manifiesto, con modo `-WhatIf`.
- Android debug: `app/src/debug/AndroidManifest.xml` y `app/src/debug/res/xml/debug_network_security_config.xml` confían en CA de usuario solo en debug. Release verificado sin esa configuración.
- APK de prueba: compilado con `-PAPI_BASE_URL=https://172.20.10.2:8443/`, firma debug V2 verificada con `apksigner`.
- CA de 30 días instalada solo en `CurrentUser` de Windows; clave privada no exportable. Health, PWA y CORS locales responden 200.
- `pwa/package.json` y `package-lock.json`: dependencias separadas runtime/build, versiones lockeadas y override `glob` parcheado.
- Commits reales en esta rama:
  - `e1fe397` — `feat(pwa): incorpora aplicacion web compatible con iPhone`.
  - `4bbd38d` — `feat(security): configura HTTPS local para pruebas Android e iPhone`.
- Pruebas: `npm run build` aprobado; preview HTTPS, health API y CORS respondieron 200 por Wi-Fi; `npm audit` reportó cero vulnerabilidades. Omar comprobó en un iPhone físico el inicio de sesión y la visualización del panel. No se consideran aprobadas la instalación en pantalla de inicio, CRUD completo, sincronización Android/iPhone, modo offline, cámara/galería ni notificaciones en iOS.

## Documentación EFT

Archivos `INFORME_RUBRICA.md`, `GUIA_ESTUDIO.md`, `EJERCICIOS_EN_VIVO.md`, `RUTAS_PROYECTO.md`, `GUIA_APK_FIRMADO.md` y `TRELLO_EVIDENCIAS.md` registran estado y evidencias comprobadas.

Commit propuesto: `docs: actualiza evidencia EFT y guía de defensa`.

Los cambios locales preexistentes de Bastián en backend y Android deben quedar fuera de cualquier commit de Omar. Los dos commits PWA indicados son los únicos que se atribuyen aquí a esta etapa; las correcciones locales de backend siguen pendientes de revisión/commit.
