# Ejercicios de modificación en vivo

Practicar en una rama descartable o copia del proyecto. No usar una base compartida durante el examen.

## Crear un campo de formulario

Agregar un campo y error asociado en `domain/model/UsuarioUiState.kt`, validar en `domain/model/ValidacionUsuario.kt`, actualizar `UsuarioViewModel.kt` y conectar el control en `ui/screens/RegistroScreen.kt`. Ejecutar `:app:testDebugUnitTest`.

## Modificar entidad y persistencia

Agregar propiedad en `data/local/room/CloroRoomEntities.kt`, actualizar versión y migración en `data/local/room/CloroRoomDatabase.kt` y `data/local/CloroSchemaMigration.kt`. Añadir prueba a `app/src/androidTest/.../CloroRoomMigrationInstrumentedTest.kt`. No usar migración destructiva.

## Agregar endpoint

Implementar DTO validado, método de servicio y ruta en `medicion/MedicionController.java`. Aplicar `@PreAuthorize` según el rol requerido y probar respuestas 2xx, 400, 401 y 403 en `MedicionCloroApiApplicationTests.java`.

## Conectar Android

Definir método Retrofit y DTO en `data/remote/CloroApi.kt`; llamar desde repositorio, exponer estado desde ViewModel con StateFlow y observarlo en Compose.

## Probar API HTTPS local en teléfono físico

Instalar la CA pública en Android y verificar que la configuración de confianza de usuario solo está en `src/debug`. Compilar con `-PAPI_BASE_URL=https://172.20.10.2:8443/`, instalar el APK debug y registrar una medición ficticia con un punto autorizado. Confirmar que aparece en la PWA por HTTPS. El `BuildConfig` release no recibe esta URL sin una propiedad release explícita; el manifiesto release no confía en CA de usuario.

## Cámara, clima y notificaciones

Explicar `CamaraGaleriaViewModel`, `ClimaViewModel` y `NotificacionesCloro.kt`. Probar permisos en el dispositivo/emulador y explicar variaciones por versión de Android.

## APK firmado

Configurar localmente `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD` en `~/.gradle/gradle.properties`, compilar `:app:assembleRelease` y comprobar con `apksigner verify --verbose`. No copiar secretos al repositorio.

## Evidencia observada

Última ejecución: `:app:check :app:assembleDebug :app:jacocoAllTestsReport` pasó; 21 unitarias y 25 instrumentadas en AVD Medium Tablet Android 16, 0 fallos. Lint: 0 errores y 43 advertencias. Backend `mvnw verify`: 18 pruebas H2 aprobadas y 92,21 % de cobertura de líneas. La demostración en vivo sigue pendiente.
