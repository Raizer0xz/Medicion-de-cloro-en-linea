# Evidencias para registrar manualmente en Trello

No se detectó una integración ni acceso al tablero Trello durante esta revisión. Estas tarjetas corresponden a trabajo comprobable. Adjuntar enlaces a commits y capturas reales cuando el equipo los registre.

## Para IE2.3.2 colaboración y arquitectura

Los aportes PWA siguientes pertenecen a Omar Piña (`oma.pina@duocuc.cl`), rama `feat/omar-ios-pwa`.

- Bastián: sincronización de mediciones, idempotencia e historial remoto. Evidencia visible en commits Android `45f8a10`, `0c2dbf7` y `a525085`, más el historial Git local.
- Bastián: pruebas instrumentadas Android y cobertura. Evidencia visible en `cc68501`; `:app:connectedDebugAndroidTest` ejecutó 25 casos en AVD Android 16.
- Omar: configurar CORS por lista explícita de orígenes para el consumo PWA. Evidencia: diff pendiente de revisión en `SecurityConfig.java` y `mvnw verify` aprobado. No tiene commit aún.
- Omar: PWA para sesión JWT, registro, puntos Jefatura, mediciones, historial, alertas/acciones, perfil, recuperación, cámara/galería local, clima y cola offline IndexedDB. Commits reales en `feat/omar-ios-pwa`: `e1fe397` (aplicación compatible con iPhone) y `4bbd38d` (HTTPS local).
- Omar: comprobó desde un iPhone físico el inicio de sesión y la visualización del panel. Registrar esta evidencia como validación manual de esos dos flujos solamente; no afirmar que las otras funciones móviles están probadas. Adjuntar una captura o grabación real si el equipo la conserva.
- Omar: comprobación de CORS configurable y migración en MariaDB 11.4 temporal. Evidencia: rama backend `feat/omar-correcciones-eft`, `mvnw verify` y pruebas REST sobre la DB desechable. No tiene commit.
- Omar: corregir compatibilidad del dialecto MariaDB reemplazando MySQL Connector/J por MariaDB Connector/J; prueba REST confirma MariaDB 11.4.14 sin la advertencia `RESERVED`. `mvnw verify`: 18/18. No tiene commit.
- Omar: restringir autenticación Basic/Form no utilizada y verificar denegación JWT/roles (401/403); sin commit.
- Omar: configurar confianza de CA de usuario solo en Android debug; manifiestos debug/release comprobados y `:app:check` + 25 instrumentadas aprobadas tras el cambio. No altera release.
- Omar: generar CA de 30 días no exportable e instalar solo la CA pública en CurrentUser Windows; configurar TLS local y preparar descarga pública de certificado. Evidencia local: cadena válida sin revocación, salud API/PWA/CORS 200 y listeners restringidos a la IPv4 Wi-Fi.
- Omar: corregir scripts DPAPI y eliminar `--host 0.0.0.0`; el preview anuncia solo la interfaz Wi-Fi. APK debug de teléfono firmado V2 para URL LAN; la release firmada sigue pendiente del keystore autorizado.
- Omar: guías de APK firmado, rúbrica y defensa. Evidencia: archivos de documentación locales, pendientes de revisión.

## Para IE3.3.2 contribuciones individuales

- Registrar por integrante tareas únicamente después de vincular commits reales; los dos hashes PWA anteriores ya están disponibles para adjuntar.
- Bastián: agregar enlaces de su historial de commits y asignar tareas existentes del proyecto Android/backend.
- Omar: vincular los commits PWA `e1fe397` y `4bbd38d` a sus tarjetas. Las correcciones del backend siguen sin commit y requieren revisión aparte.
- Omar: documentar la prueba MariaDB con el contenedor independiente `cloro-mariadb-eft-qa-20261213` en `127.0.0.1:3308`, dejando claro que es solo QA local.
- Adjuntar reportes de pruebas generados, con fecha, comando, entorno y resultado observado.
- Adjuntar evidencia de revisión mutua, como comentarios sobre PR o revisión de cambios, solo si realmente ocurrió.

No crear tarjetas retrospectivas con fechas o capturas inventadas. Las pruebas físicas distintas de login y panel, sincronización entre dispositivos y correcciones de backend pendientes de commit no deben marcarse como terminadas.
