# Evidencias para registrar manualmente en Trello

## Estado actual del acceso

El conector Trello no está instalado/conectado a esta sesión y el enlace del tablero no se pudo leer. No se editaron tarjetas, miembros, checklists ni listas. No crear duplicados ni mover tarjetas hasta poder inspeccionar las existentes. Para habilitar acceso, conecta Trello desde ChatGPT → Configuración → Apps/Plugins; autentícate directamente con Atlassian y revisa los permisos solicitados. No compartas contraseña ni token en el chat.

### Pasos para habilitarlo

1. En ChatGPT web, abre tu avatar → **Configuración** → **Apps** o **Plugins** (el nombre depende de la interfaz disponible).
2. Busca **Trello** en el directorio y selecciona **Instalar plugin** si aparece.
3. En la ficha de Trello, pulsa **Conectar** o continúa el flujo de configuración.
4. Inicia sesión directamente en Atlassian con la cuenta que puede editar el tablero `09squhn3`.
5. Revisa las acciones/permisos que solicita el conector y autoriza la conexión de Trello. No pegues contraseña, token ni clave API en esta conversación.
6. Vuelve a este chat y escribe **“Trello conectado; revisa el tablero”**. Si el workspace Duoc UC bloquea la app, solicita a su administrador que la habilite.

La conexión permite revisar el tablero existente para evitar duplicados; cualquier tarjeta marcada como Hecho se contrastará con un commit o prueba real.

La prueba instrumentada más reciente quedó incompleta por desaparición del AVD (`emulator-5554`): Gradle recibió 11 de 26 casos y reportó dispositivo no encontrado. Una ejecución histórica aprobada no debe sustituir el resultado más reciente en las tarjetas.

Se prepararon siete documentos PDF/HTML en `DEFENSA_FINAL_OMAR/`; son material de estudio, no evidencia de defensa aprobada.

Estas evidencias corresponden a trabajo comprobable. Adjuntar enlaces a commits y capturas reales cuando el tablero esté conectado.

## Para IE2.3.2 colaboración y arquitectura

Los aportes PWA siguientes pertenecen a Omar Piña (`oma.pina@duocuc.cl`), rama `feat/omar-ios-pwa`.

- Bastián: sincronización de mediciones, idempotencia e historial remoto. Evidencia visible en commits Android `45f8a10`, `0c2dbf7` y `a525085`, más el historial Git local.
- Bastián: pruebas instrumentadas Android y cobertura. Evidencia visible en `cc68501`; `:app:connectedDebugAndroidTest` ejecutó 25 casos en AVD Android 16.
- Omar: restringir autenticación Basic/Form no utilizada y configurar CORS mediante lista explícita de orígenes. Commit backend `b7c4efb`. `mvnw.cmd -B verify` pasó; no registrar esto como evidencia de despliegue público.
- Omar: PWA para sesión JWT, registro, puntos Jefatura, mediciones, historial, alertas/acciones, perfil, recuperación, cámara/galería local, clima y cola offline IndexedDB. Commits reales en `feat/omar-ios-pwa`: `e1fe397` (aplicación compatible con iPhone) y `4bbd38d` (HTTPS local).
- Omar: comprobó desde un iPhone físico el inicio de sesión y la visualización del panel. Registrar esta evidencia como validación manual de esos dos flujos solamente; no afirmar que las otras funciones móviles están probadas. Adjuntar una captura o grabación real si el equipo la conserva.
- Omar: alinear driver/configuración con MariaDB y añadir migración SQL aditiva. Commit `290deec`. La migración no se ejecutó en esta suite; documentar por separado la ejecución anterior en MariaDB QA.
- Omar: validar rango de medición y campos obligatorios de punto. Commit `bdabe61`; pruebas unitarias específicas incluidas en la suite.
- Omar: pruebas de solicitudes, permisos y fixtures de integración. Commit `88baed7`; suite final `mvnw.cmd -B verify`: 18/18 aprobadas, JaCoCo 92,2 % de líneas (533/578), umbral cumplido.
- Omar: README técnico de MariaDB/migración y registro de resultados reales. Commit `c8f3efc`.
- Omar: Android unit tests repetidos con `:app:testDebugUnitTest --rerun-tasks`: 21/21 aprobadas. `:app:lintDebug --rerun-tasks` terminó correctamente con 43 advertencias; adjuntar/revisar el reporte `app/build/reports/lint-results-debug.html` antes de afirmar ausencia de advertencias.
- Omar: `npm run build` en `pwa/` completó correctamente. No hay script de pruebas unitarias PWA configurado en `pwa/package.json`.
- Omar: configurar confianza de CA de usuario solo en Android debug; manifiestos debug/release comprobados y `:app:check` + 25 instrumentadas aprobadas tras el cambio. No altera release.
- Omar: generar CA de 30 días no exportable e instalar solo la CA pública en CurrentUser Windows; configurar TLS local y preparar descarga pública de certificado. Evidencia local: cadena válida sin revocación, salud API/PWA/CORS 200 y listeners restringidos a la IPv4 Wi-Fi.
- Omar: corregir scripts DPAPI y eliminar `--host 0.0.0.0`; el preview anuncia solo la interfaz Wi-Fi. APK debug de teléfono firmado V2 para URL LAN; la release firmada sigue pendiente del keystore autorizado.
- Omar: guías de APK firmado, rúbrica y defensa. Evidencia: archivos de documentación locales, pendientes de revisión.

## Para IE3.3.2 contribuciones individuales

- Registrar por integrante tareas únicamente después de vincular commits reales; los hashes listados aquí ya corresponden a commits locales verificables.
- Bastián: agregar enlaces de su historial de commits y asignar tareas existentes del proyecto Android/backend.
- Omar: vincular los commits PWA `e1fe397`, `4bbd38d`, los commits backend `b7c4efb`, `290deec`, `bdabe61`, `88baed7`, `c8f3efc` y el commit documental `244f4da` a tarjetas separadas por trabajo real.
- Omar: documentar la prueba MariaDB con el contenedor independiente `cloro-mariadb-eft-qa-20261213` en `127.0.0.1:3308`, dejando claro que es solo QA local.
- Adjuntar reportes de pruebas generados, con fecha, comando, entorno y resultado observado.
- Adjuntar evidencia de revisión mutua, como comentarios sobre PR o revisión de cambios, solo si realmente ocurrió.

No crear tarjetas retrospectivas con fechas o capturas inventadas. Las pruebas físicas distintas de login y panel, sincronización entre dispositivos y correcciones de backend pendientes de commit no deben marcarse como terminadas.
