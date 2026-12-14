# Aportes de Omar Piña

## Resumen para la revisión de entrega

| Etapa o área | Aporte con evidencia de Omar |
| --- | --- |
| Estructura inicial | [Organización del proyecto Android](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/42d7511). |
| Evaluaciones parciales | [Retroalimentación](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/cb35f3e), [navegación y sesión](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/4515972), [cámara y galería](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/6a431db) y [gestión de puntos con Room](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/1f1e4ee). |
| Android EFT | [Interfaz, permisos y pruebas](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/aa8cabc). La variante USB tiene [documentación del APK y un parche de historial y validación](entrega/README.md). |
| PWA | [Cliente web inicial para iPhone](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/e1fe397) y [panel adaptable, filtros y gestión por granja](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/f6fddb9). |
| Backend y MariaDB | [Control de acceso y mediciones de terreno](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/657504f), [pruebas de permisos y solicitudes](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/88baed7) y [migración de granjas con nombres largos](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/5c3e2ef). |
| Entrega transversal | [APK, cobertura y siete PDF](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/f254576), [HTTPS y Wi-Fi local](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/6a95bcf) y [verificación de compilación y migraciones](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/600392a). |

Las ramas de entrega son
[`entrega/omar-eft-2026-12-14` de Android y PWA](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/tree/entrega/omar-eft-2026-12-14)
y [`entrega/omar-eft-2026-12-14` de backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/omar-eft-2026-12-14).
El [listado para Trello](docs/trello-nuevo-eft.md) conserva también las
contribuciones acreditadas de Bastián y las actividades colaborativas.

## Historial de trabajo

Autor de los commits PWA: Omar Piña <oma.pina@duocuc.cl>. Rama: `feat/omar-ios-pwa`. La identidad global no se modificó y el historial/aportes originales de Bastián se conservaron.

## Backend, rama `feat/omar-correcciones-eft`

- Archivo: `src/main/java/com/example/medicion_cloro_api/config/SecurityConfig.java`.
- Cambio: lista explícita de orígenes CORS, métodos/headers para REST y activación del soporte CORS de Spring Security.
- Cambios comprometidos en `feat/omar-correcciones-eft`:
  - `b7c4efb` — `fix(api): restringe autenticacion y configura CORS`.
  - `290deec` — `fix(db): alinea conexion MariaDB y agrega migracion segura`.
  - `bdabe61` — `fix(api): valida rangos de medicion y datos del punto`.
  - `88baed7` — `test(api): cubre validaciones de solicitudes y permisos`.
  - `c8f3efc` — `docs(api): registra configuracion y resultados de verificacion` (README backend).
- Verificación ejecutada: `mvnw.cmd -B verify` aprobó 18 pruebas (10 API, 6 integración de roles y 2 validaciones), cero fallos/errores/omisiones; JaCoCo reportó 533/578 líneas cubiertas (92,2 %) y cumplió el umbral configurado. La suite usa H2; esto no sustituye pruebas contra MariaDB.
- Pruebas REST en MariaDB 11.4 independiente, preflight CORS y migración sobre esquema legado ficticio son evidencias anteriores registradas en `.qa-backend`; esta ejecución no las repitió.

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

La documentación local registra la evidencia y las pruebas descritas arriba. Commits documentales: `244f4da` (contribuciones/Trello) y `c8f3efc` (README backend). Los cambios locales preexistentes de Bastián en Android y backend se excluyeron de los commits de Omar.
