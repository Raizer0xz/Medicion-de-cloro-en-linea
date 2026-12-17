# Evaluación EFT DSY1105

La [verificación de entrega](docs/resultados-eft.md) mantiene los resultados por variante y fecha. El [APK de evaluación USB](entrega/README.md) cuenta con firma v2 verificada. Las guías de defensa incluyen una [simulación con los 13 indicadores](DEFENSA_FINAL_OMAR/07_Simulacion_Defensa_13_IE.pdf).

Estado actualizado al 13-12-2026. La pauta informada por el equipo suma 100 puntos. El puntaje del examen depende de la demostración individual y no se predice como nota final.

| Indicador | Puntos | Estado con evidencia actual |
|---|---:|---|
| IE1.3.1 | 4 | Parcial. Android valida formularios y API maneja errores. Se requiere demostrar casos inválidos en vivo. |
| IE2.3.1 | 5 | Parcial. Room, migraciones y pruebas instrumentadas existen. Se requiere demostrar persistencia offline ante evaluador. |
| IE2.3.2 | 5 | Parcial. Git conserva aportes de ambos integrantes y las ramas de Omar se comprobaron en GitHub. El tablero nuevo requiere conexión. |
| IE2.4.1 | 5 | Parcial. Cámara/galería, permisos y notificaciones Android están implementados. Pruebas físicas pendientes. PWA tiene input local de cámara/galería y avisos locales, aún sin iPhone. |
| IE2.4.2 | 5 | Parcial. Debe hacerse la modificación de recurso nativo en vivo. |
| IE3.1.1 | 5 | Parcial. Compose, navegación adaptable y formularios presentes. Requiere demostración individual. |
| IE3.1.2 | 7 | Parcial. API REST, entidades, JWT, roles, Retrofit. Arquitectura backend es monolito modular, no microservicios independientes. |
| IE3.1.3 | 12 | Pendiente de defensa. PWA incluye formularios funcionales existentes, pero el indicador requiere crear un nuevo formulario ante evaluador. |
| IE3.1.4 | 20 | Parcial. Ambos backends validaron una copia MySQL migrada con datos ficticios. Requiere modificación cruzada en vivo y prueba multidispositivo. |
| IE3.2.1 | 5 | Parcial. Pruebas unitarias Android/backend ejecutadas. Preparar explicación de fixtures, aserciones y cobertura. |
| IE3.2.2 | 15 | Parcial. Aprobaron 21 unitarias Android y 22 pruebas del backend en la verificación registrada. La última corrida instrumentada quedó bloqueada por el emulador. Se requiere demostrar la prueba ante el evaluador. |
| IE3.3.1 | 5 | Parcial. El APK firmado USB verifica con firma v2 y SHA-256. Queda el APK firmado con la dirección HTTPS definitiva y la explicación en defensa. |
| IE3.3.2 | 7 | Parcial. Se verificaron commits de Omar y se levantó el historial de aportes de ambos. Falta incorporar las evidencias al tablero nuevo. |

## Resultados comprobados

- Android `:app:check`: aprobado, incluye Lint, unit tests y umbral de dominio.
- Android `:app:check :app:assembleDebug :app:jacocoAllTestsReport`: aprobado tras añadir confianza de CA de usuario solo al manifiesto de depuración. Incluye Lint y pruebas unitarias.
- Android `:app:connectedDebugAndroidTest`: 25/25 pruebas aprobadas en AVD Medium Tablet Android 16.
- Cobertura Android combinada más reciente: 57,69 % de líneas (2.580 cubiertas/4.472 totales). La cobertura de dominio sigue en 96,63 % (86/89), con umbral verificado por Gradle.
- Lint Android más reciente: 0 errores y 43 advertencias. No se declara Lint limpio; revisar el reporte antes de eliminar avisos de dependencias/recursos.
- Backend `mvnw verify`: 18 pruebas aprobadas con H2. Cobertura JaCoCo más reciente: 92,21 % de líneas (533/578), umbral configurado de 80 % satisfecho.
- En la verificación previa se usó el contenedor de pruebas `cloro-mariadb-eft-test` en `127.0.0.1:3307`; esa instancia es histórica. La sesión del 13-12 creó una instancia nueva e independiente descrita abajo, sin tocar el contenedor anterior ni volúmenes.
- Spring Boot conectó a MariaDB. Registro/login JWT, GET puntos, POST medición e historial de medición funcionaron con datos ficticios. CORS preflight localhost:5173 aprobó.
- PWA `npm run build` (incluye `tsc -b`): aprobado tras restringir preview/dev a host explícito; `npm audit` reportó 0 vulnerabilidades. Safari/iPhone y sincronización simultánea siguen sin prueba física.
- CA local y certificado servidor generados con 30 días y SAN `172.20.10.2`; clave privada de CA no exportable (`RSACng ExportPolicy=None`). CA pública instalada solo en `CurrentUser\Root` del usuario Windows `omar_`; certificado servidor y contraseña DPAPI se mantienen en `pwa/.local-certs/`. `git check-ignore` cubre CER, PFX, DPAPI y manifiesto; ninguno está rastreado.
- Nueva verificación MariaDB 11.4.14: contenedor independiente `cloro-mariadb-eft-qa-20261213`, puerto `127.0.0.1:3308`, sin volumen montado, health `healthy`; permaneció activo al terminar. No se inició, detuvo ni alteró otro contenedor.
- La migración SQL se aplicó dos veces a un esquema legado ficticio dentro de ese contenedor. Conservó la fila `(id=91, punto_id=7, registrada_por=qa-legacy)`, agregó las tres columnas requeridas y el índice compuesto de tres columnas.
- Spring Boot respondió `UP` en puerto QA 18081 y conectó a `medicion_cloro_qa`. API: registro 201, login JWT, listado de granjas y puntos, POST medición 201, reintento idempotente devolvió el mismo ID, historial, PUT 200, medición negativa 400, acceso sin JWT 401, POST de Auditor 403, DELETE de Operario 403 y CORS preflight 200 desde la PWA.
- Tras sustituir MySQL Connector/J por MariaDB Connector/J y usar `jdbc:mariadb:`, Spring identificó el motor/dialecto MariaDB 11.4.14 sin el error de metadatos `RESERVED`. Se quitó el dialecto redundante y se desactivaron Basic/Form con un usuario fallback que siempre rechaza credenciales; los casos probados devolvieron 401/403 según rol. Las 18 pruebas `mvnw verify` pasaron después de esos cambios. Evidencia de MariaDB y API se conservó en `.qa-backend/` y no se incluye en ZIP.
- ZIP regenerados y escaneados: Android (155 entradas), backend (78) y PWA (20). No contienen rutas de certificados, claves, keystores, `.env`, configuraciones locales, caches ni carpetas de build. Escaneo de contenido: sin marcadores de claves privadas, JWT con forma de token ni asignaciones directas de contraseñas. Los SHA-256 finales se entregan fuera de este archivo.
- Vite preview local sirvió HTML, manifest, service worker e icono PNG personalizados con HTTP 200. La autenticación y sincronización en un navegador real no se validaron de extremo a extremo.
- Sesión HTTPS local actual: health API 200, PWA 200 y CORS preflight 200. Puertos verificados ligados solo a `172.20.10.2`: 8443 API, 4173 PWA y 8765 descarga del certificado público; no escuchan en `0.0.0.0`. El endpoint HTTP 8765 sirve únicamente el `.cer` público.
- APK Android debug para teléfono compilado con `-PAPI_BASE_URL=https://172.20.10.2:8443/`; `apksigner verify` confirmó firma debug V2. El `BuildConfig` release permaneció vacío para API URL sin propiedad de release; manifiesto release no incluye `networkSecurityConfig` ni `usesCleartextTraffic`, mientras debug sí confía en CA de usuario. La release firmada actual sigue pendiente del keystore de Bastián.
- Auditoría npm luego del override compatible: 0 vulnerabilidades en el árbol instalado.
- APK histórico `app/release/app-release.apk`: firma válida V2. Certificado SHA-256 `37611733487ba7f3ac6c0330afd38fb3803242719eebf0c71619cf0c35729a3d`. No se encontró su clave privada. APK release actual no firmado.

## Arquitectura y colaboración

Spring Boot es un monolito modular desplegable como una aplicación, no una arquitectura de microservicios independientes. Cambiarlo requeriría trabajo de despliegue y comunicación distribuida que no se justifica para esta corrección EFT.

Los commits recientes observados en Android son de Bastián e incluyen sincronización, manejo de sesiones/alertas, release y pruebas instrumentadas. Los cambios locales de Bastián en ambos repositorios se conservaron. Omar añadió CORS configurable y una PWA en ramas locales. No se hicieron commits ni push. El acceso a Trello no está disponible.

## Anexo de verificación — 14-12-2026

Este anexo registra las comprobaciones ejecutadas en esta sesión y prevalece sobre los conteos históricos cuando exista diferencia.

- Backend: `mvnw test` y `mvnw verify` aprobados con **22 pruebas, 0 fallidas, 0 errores** en H2. JaCoCo: **91,78 % de líneas (726/791)**; se cumplió el umbral de 80 %. Se agregó integración para gestión de usuarios, asignación de granjas, rechazo de escalamiento y aislamiento de empresas. No se ejecutó la suite contra MariaDB.
- PWA: `npm run build` aprobado, incluyendo comprobación UTF-8, TypeScript y Vite; el bundle usa `https://172.20.10.2:8443`. No hubo prueba física de Safari/iPhone en esta sesión.
- Android: `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:jacocoDomainRulesVerification`, `:app:jacocoDebugUnitTestReport` y `:app:assembleDebug` aprobados. Pruebas unitarias **21/21**. JaCoCo dominio **96,63 % (86/89 líneas)**; global unitarias **2,46 % (116/4.708 líneas)**. Lint **0 errores y 40 advertencias**. No se ejecutaron instrumentadas: ADB no pudo crear `\\.android` y no se detectó emulador.
- APK: `app/release/app-release.apk` es anterior (02-12-2026) y su firma v2 verifica; **no es el APK de esta compilación**. El APK debug recién generado no sustituye un release firmado. No se localizó una clave autorizada para firmar release.
- Servicios HTTPS locales: al cierre no se encontraron listeners en 8443, 4173 ni 18081. No se marca como aprobada la comprobación en vivo desde iPhone/Android ni la sincronización física.
- Base de evaluación: no se aplicó `V5__administrador_plataforma.sql` ni se modificó una cuenta. El nuevo rol y las migraciones solo se comprobaron en código/pruebas H2. Se requiere respaldo y aplicación controlada en QA.
- Cuenta Omar: bloqueada por confirmación. Antes de cambiar el rol a `ADMINISTRADOR_PLATAFORMA`, Omar debe confirmar que la cuenta objetivo usa exactamente `oma.pina@duocuc.cl`. No se leyó ni modificó su registro, contraseña o historial.
- Git (estado histórico al tomar ese anexo): ambos repositorios tenían cambios locales sin commit. En esta sesión posterior se hicieron dos commits locales exclusivamente documentales, detallados en el anexo siguiente; no hubo push, merge, rebase ni cambios a `main`/`develop`.
- Trello: no se inspeccionó ni editó el tablero; las evidencias reales siguen pendientes.

### Estado de cierre

El cierre técnico **no está completo**. Bloquean el cierre: confirmar el correo de Omar; respaldar QA y aplicar/probar la migración; levantar la versión actualizada para pruebas; probar físicamente iPhone, Android y sincronización; ejecutar instrumentadas con ADB/AVD; firmar el release actual con una clave autorizada; revisar Trello; revisar hallazgos de Lint; y completar demostraciones individuales. Los indicadores que exigen defensa no se declaran aprobados.

## Pendientes obligatorios antes de declarar cumplimiento

- Obtener keystore anterior de Bastián por canal seguro, firmar release actual y comparar huella.
- Instalar y confiar manualmente la CA en el iPhone y Android; luego probar Safari, iniciar sesión y verificar sincronización de mediciones en ambos sentidos. La prueba física aún no ocurrió.
- Probar Android e iPhone simultáneamente contra un backend/base de prueba y confirmar roles, offline y recuperación.
- Revisar los cambios de Omar y autorizar commits separados. Documentar los hashes reales.
- Revisar el tablero Trello y registrar solo actividad verificable.
- Practicar los indicadores que dependen de creación/modificación en vivo y explicación individual.

## Anexo de cierre — verificación posterior

- `:app:connectedDebugAndroidTest` no terminó correctamente en la ejecución reciente. El AVD `emulator-5554` desapareció de ADB durante la prueba: 11 de 26 tests recibidos, 1 marcado fallido, resto no ejecutado; Gradle reportó `device 'emulator-5554' not found`. No se detuvo manualmente el emulador ni se borraron sus datos.
- `:app:assembleDebug` se reintentó después. Falló en `compileDebugJavaWithJavac` al leer un artefacto transformado de Gradle (`AccessDeniedException` en `lifecycle-livedata-2.11.0-api.jar`). Por tanto no se instaló una compilación nueva. ADB dejó de mostrar la tableta; no se inició otro emulador.
- Se generaron siete PDF de estudio y defensa en `DEFENSA_FINAL_OMAR/`. Chrome headless los generó; se verificó que cada archivo supera 70 KB y comienza con la firma `%PDF-`. Estos documentos no sustituyen las pruebas pendientes ni certifican cierre de rúbrica.
- La prueba de acceso remoto 4G/5G con el computador apagado continúa pendiente. No se publicó el backend, no se contrató alojamiento y el servicio local no es accesible desde fuera de la red.
- Trello permanece sin actualizar: el conector está disponible en el directorio, pero no instalado/conectado en esta sesión y la página del tablero no puede leerse. No se alteraron tarjetas, miembros ni estados. Requiere conexión de la cuenta Trello autorizada en ChatGPT.
- No se creó un commit de código Android/PWA en este paso porque el árbol contiene cambios mixtos y la instrumentada quedó incompleta. Sí se registraron por separado dos commits documentales de Omar; no se atribuyeron ni comprometieron archivos de código en bloque.

### Verificación Android posterior

- `:app:assembleDebug` terminó correctamente usando una caché Gradle QA alternativa, sin borrar la caché que había fallado. APK: `app/build/outputs/apk/debug/app-debug.apk`; SHA-256 `9E9F6AF1EA1B1F060C1B5ACFFC2F01F006930AC94EED75C94C89EB1CC6CD2954`; `apksigner verify` confirmó firma debug V2. Esta no es una firma release.
- `:app:testDebugUnitTest`: **21 tests, 0 fallos, 0 errores, 0 omitidos**.
- `adb install -r` instaló el APK en el AVD Medium_Tablet existente (`emulator-5554`) y lanzó `com.example.medicindecloroenlnea.qa`. El uso de `-r` actualizó el paquete sin desinstalarlo. El proceso quedó en `MainActivity`.
- Captura real de la pantalla de inicio: `DEFENSA_FINAL_OMAR/captura-android-tablet.png`. En esta captura de tablet landscape se observan controles del sistema flotantes que cubren parte del formulario y un hero/campos muy extendidos horizontalmente; la revisión visual completa queda pendiente. No se modificó la interfaz durante esta verificación.
- La suite instrumentada anterior recibió 11/26 resultados y marcó un caso fallido cuando ADB reportó `device 'emulator-5554' not found`; no se obtuvieron resultados de los otros 15 casos. Debe repetirse en el mismo AVD cuando la persona pueda mantenerlo conectado y después de que termine de revisar la vista previa.
- La PWA permanece en vista previa Chrome iPhone 13; no se ejecutó desde Safari físico en este paso. La prueba de acceso remoto con datos móviles y computador apagado permanece pendiente.
- Commits documentales locales de Omar en `feat/omar-ios-pwa`: `9f9196c` (siete guías PDF y fuentes; rúbrica/evidencias) y `c7e4bf8` (pasos para conectar Trello). Ambos usan `Omar Piña <oma.pina@duocuc.cl>`. Sin push ni merge.

### Verificación MySQL de la entrega

- V1–V6 preservaron las siete tablas originales, nueve claves foráneas y las
  filas ficticias. Ambas versiones comprobaron el esquema y el historial en
  MySQL 8.4.13. La entrega también verificó autenticación, roles e idempotencia.
- Pasaron las 22 pruebas H2 y el umbral de cobertura. JaCoCo registró
  91,40 % de líneas (723/791). Los [resultados de entrega](docs/resultados-eft.md#verificación-de-compatibilidad-mysql)
  documentan el alcance de la prueba.
- Quedan pendientes la demostración individual, las instrumentadas, la
  sincronización física con URL pública y el APK firmado para esa URL.


## Actualización de evidencia (15-12-2026)

Se mantienen los 13 indicadores en estado parcial/pendiente hasta la defensa individual. Hoy se verificaron 21 pruebas unitarias Android aprobadas; 22 pruebas Maven/H2 aprobadas y JaCoCo de backend con 723 de 791 líneas cubiertas (91,40 %); compilación de producción PWA y prueba automatizada Chrome móvil de guardado offline y sincronización; y APK Wi-Fi firmado con v2 verificada. La tarea instrumentada se intentó, pero no ejecutó casos porque `emulator-5556` no entregó propiedades y Gradle lo clasificó con nivel API desconocido. No se verificaron datos móviles, Wi-Fi Duoc UC, tablet física, correo/WhatsApp automático, cambios de perfil ni administración remota de fotografías. El servicio no está disponible con el computador apagado.


Cambio de red: la PWA resuelve la API en el mismo origen HTTPS, pero IndexedDB no migra entre IPs. El cambio de dirección con pendientes sigue siendo un bloqueo y debe declararse en la defensa.
