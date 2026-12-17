# Medición de cloro en línea

Aplicación Android para registrar mediciones de cloro por granja, consultar el
historial, atender alertas y hacer seguimiento de acciones correctivas.

## Entrega original con validación integral

- [Resultados de las pruebas, cobertura y conexión USB](entrega/README.md)
- [Backend de la misma entrega](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/original-pc)

La rama conserva el identificador de la variante USB y las ocho pruebas de
`FlujoMedicionTest`. Incorpora las pruebas de `qa/validacion-integral-2026-12-17`
(`6f0c81f`) junto con los cambios de la app que ejercitan.

## Probar la aplicación

1. Abre el proyecto en Android Studio con JDK 21 y Android SDK 37.
2. Para una prueba local, selecciona **Crear cuenta**, usa datos ficticios y
   marca la opción de demostración en el dispositivo. Al volver a iniciar sesión,
   activa también el modo de demostración local.
3. Usa **Puntos**, **Alertas** y **Perfil** para revisar los datos y los permisos.
   Un auditor solo puede consultar mediciones.
4. Para usar el servidor, inicia la API y deja desactivada la demostración local.
   Las cuentas remotas y locales se autentican por separado. El registro en el
   servidor puede requerir una cuenta administradora.

La aplicación guarda mediciones en SQLite y sincroniza los cambios pendientes
cuando dispone de una sesión remota y conexión. Las pruebas de red usan un
servidor simulado con datos ficticios.

## Compilar desde PowerShell

```powershell
.\gradlew.bat :app:assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. La variante
debug usa el sufijo `.qa` y la URL predeterminada del emulador
`http://10.0.2.2:8080/`. La propiedad Gradle `API_BASE_URL` permite cambiarla.

Para conectar un teléfono por USB con el backend del PC en el puerto 8080,
activa la depuración USB, acepta la autorización y ejecuta lo siguiente.

```powershell
adb -d reverse tcp:8080 tcp:8080
.\gradlew.bat "-PAPI_BASE_URL=http://127.0.0.1:8080/" :app:installDebug
```

Para la variante release configura `RELEASE_API_BASE_URL` con HTTPS y barra
final. La variante USB usa la dirección de bucle local y la firma de la entrega.
Consulta las [instrucciones de compilación y firma](entrega/README.md).
