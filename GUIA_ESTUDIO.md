# Guía de estudio y defensa EFT

## Arquitectura

Android usa Jetpack Compose, ViewModel y StateFlow. Los repositorios conectan Room con Retrofit. Las mediciones se guardan localmente y el worker sincroniza pendientes cuando vuelve la conectividad. Spring Boot expone REST y valida JWT/roles antes de acceder a JPA y MariaDB. El backend es modular monolítico.

## Rutas para explicar

- Android API y modelos: `app/src/main/java/com/example/medicindecloroenlnea/data/remote/CloroApi.kt`.
- Persistencia de mediciones y sincronización: `app/src/main/java/com/example/medicindecloroenlnea/data/repository/LocalCloroRepository.kt`.
- Room: `app/src/main/java/com/example/medicindecloroenlnea/data/local/room/CloroRoomDatabase.kt` y `CloroRoomEntities.kt`.
- WorkManager: `app/src/main/java/com/example/medicindecloroenlnea/data/remote/CloroSyncWorker.kt`.
- Registro: `app/src/main/java/com/example/medicindecloroenlnea/ui/screens/RegistroScreen.kt` y `ui/viewmodels/UsuarioViewModel.kt`.
- Cámera/galería: `ui/screens/CamaraGaleriaScreen.kt` y `ui/viewmodels/CamaraGaleriaViewModel.kt`.
- Clima: `data/remote/OpenMeteoApi.kt` y `ui/viewmodels/ClimaViewModel.kt`.
- Backend seguridad: `src/main/java/com/example/medicion_cloro_api/config/SecurityConfig.java`, `usuario/JwtAuthenticationFilter.java`.
- Backend mediciones: `medicion/MedicionController.java`, `MedicionService.java`, `Medicion.java`.
- Migración `src/main/resources/db/migration/V1__alinear_esquema_medicion_cloro.sql`: probada dos veces en esquema legado ficticio MariaDB 11.4; no se aplicó a una base real/compartida.

## Preguntas sugeridas

**¿Qué aporta MVVM?** Separa estado/interacción de interfaz y acceso a datos. La pantalla observa StateFlow del ViewModel.

**¿Cómo evitan perder mediciones sin conexión?** Se escriben en Room antes de intentar sincronizar. El worker reintenta las pendientes y el backend acepta clave de idempotencia.

**¿Qué protege JWT?** El filtro valida token y establece identidad. Las reglas de método limitan acciones por roles. El cliente envía el token como Bearer.

**¿El backend es de microservicios?** No. Es un monolito modular desplegable como una aplicación Spring Boot.

**¿Qué verificaron?** Android `:app:check :app:assembleDebug :app:jacocoAllTestsReport`, 21 pruebas unitarias y 25 instrumentadas en AVD Android 16. Lint acabó con 0 errores y 43 avisos. Backend `mvnw verify` pasó 18 pruebas H2; JaCoCo registró 92,21 % de líneas (533/578). La API también se probó con MariaDB desechable.

**¿Qué verificaron de la migración?** Se aplicó dos veces en MariaDB 11.4 a un esquema legado de prueba. Se confirmó que conserva una fila anterior y añade columnas e índice.

**¿Cómo evita duplicados la cola web?** Conserva un UUID de operación en IndexedDB y reutiliza ese UUID como `Idempotency-Key` al reintentar. La cola se filtra por el ID de usuario.

**¿Qué falta comprobar en iPhone?** Confiar en la CA local en Ajustes, abrir `https://172.20.10.2:4173`, instalar desde Safari, iniciar sesión y registrar una medición ficticia. Después comprobar que aparece en Android con el APK debug LAN. No se ha ejecutado en un iPhone físico.

**¿Cuál es la cobertura Android?** El último reporte combinado mostró 57,69 % de líneas (2.580/4.472); el dominio, 96,63 % (86/89). La cifra general no equivale al porcentaje de dominio ni garantiza la defensa.

**¿La CA HTTPS ya está instalada?** Sí, solo en `CurrentUser\Root` del usuario Windows. Tiene 30 días, SAN `172.20.10.2` y su clave RSA privada no es exportable. El certificado público para los teléfonos está en `http://172.20.10.2:8765/cloro-pwa-root-30d.cer`; la huella SHA-256 es `90970070D436EC6DEEB83C94CE86F5FF73A0E57354BB96345F7C6B270FC58F3F`. Los detalles de instalación y retirada están en `pwa/README.md`.

**¿Qué hace la PWA offline?** Muestra la copia local del historial y encola mediciones nuevas. La administración de puntos necesita conexión. Las fotos solo se previsualizan localmente, porque no hay endpoint de carga.

## Comandos

```powershell
.\gradlew.bat :app:check
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:assembleRelease
```

En backend: `.\mvnw.cmd verify`. Nunca ejecutar la migración manual en una base compartida sin respaldo y autorización.
