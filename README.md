# Medición de cloro en línea

Aplicación académica para el proyecto de medición de cloro en línea.

## Equipo y repositorios

Participan Omar Piña y Bastián. El historial de ambos repositorios conserva
las contribuciones del equipo y las ramas preparadas para la entrega.

- [Android y cambios de la EFT](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commits/feat/cobertura-eft)
- [Backend y cambios de la EFT](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commits/feat/preparacion-eft)

## Flujo actual

1. Inicia la API y abre la compilación Debug en un emulador Android.
2. En **Crear cuenta**, elige Operario o Auditor y una granja de la API. También
   puedes iniciar sesión con una cuenta existente del mismo servidor.
3. En **Puntos**, selecciona una granja asignada y abre el historial de un punto.
4. Pulsa **Registrar medición**, ingresa un nivel entre 0 y 20 mg/L y guarda.
   La medición queda en el servidor y aparece en el historial. El auditor tiene
   acceso de lectura y puede consultar el historial.
5. Si la conexión falla durante el guardado, reintenta con el mismo valor.
   Android conserva la clave de solicitud hasta recibir la confirmación del servidor.

La sesión JWT se mantiene en memoria. Usa **Cerrar sesión** para cambiar de cuenta.
En **Perfil** puedes actualizar tu nombre y dirección. También puedes generar un
código de recuperación con tu contraseña actual. Guárdalo antes de cerrar sesión.
Si luego olvidas la contraseña, usa **Olvidé mi contraseña** con ese código.
Cada código se puede usar una vez y generar uno nuevo reemplaza al anterior.

| Rol | Acceso en el modo conectado |
| --- | --- |
| Auditor | Consulta puntos e historial |
| Operario | Consulta, registra y edita mediciones permitidas |
| Supervisor | Acceso de operario, registro de acciones correctivas y cierre de alertas verificadas |
| Jefatura | Administración de puntos y eliminación de mediciones permitidas |

El registro público admite Operario y Auditor. Supervisor y Jefatura se asignan
administrativamente en la API. Las mediciones asociadas a alertas se protegen
contra edición y eliminación.

En **Puntos** se muestra el clima de Santiago como referencia regional para
planificar visitas. La consulta va a Open-Meteo por HTTPS y no envía el JWT,
identificadores de granjas ni datos del usuario.
El código fuente de la API está en
[Backend de medición de cloro](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/feat/preparacion-eft).

| Método | Endpoint | Uso |
| --- | --- | --- |
| GET | `/api/v1/auth/granjas` | Granjas disponibles para el registro |
| POST | `/api/v1/auth/registro`, `/api/v1/auth/login` | Crear cuenta o iniciar sesión |
| GET | `/api/v1/granjas`, `/api/v1/puntos` | Datos asignados a la cuenta autenticada |
| GET | `/api/v1/mediciones?puntoId={id}` | Historial del punto |
| POST | `/api/v1/mediciones` | Registrar con el encabezado `Idempotency-Key` |
| PUT, DELETE | `/api/v1/mediciones/{id}` | Editar o eliminar una medición |
| POST, PUT, DELETE | `/api/v1/puntos`, `/api/v1/puntos/{id}` | Administrar puntos como Jefatura |
| PUT | `/api/v1/usuarios/perfil` | Editar nombre y dirección |
| POST | `/api/v1/usuarios/perfil/codigo-recuperacion`, `/api/v1/auth/recuperar-clave` | Generar o usar un código de recuperación |
| GET, POST, PUT | `/api/v1/alertas`, `/api/v1/alertas/{id}/acciones`, `/api/v1/alertas/{id}/cerrar` | Consultar alertas y gestionar acciones correctivas |
| GET externo | `https://api.open-meteo.com/v1/forecast` | Temperatura y precipitación en Santiago |

## Demostración local

Para utilizar las cuentas y los datos de SQLite en el dispositivo, compila
con `-PCLORO_DEMO_LOCAL=true`. En esta modalidad, la administración de puntos
registra una medición inicial y la pantalla de alertas permite probar acciones
correctivas con fotos en almacenamiento local.

En modo conectado las acciones se guardan como texto en el backend y el cierre
requiere una acción y una medición posterior en rango normal.

Los perfiles de supervisor y jefatura pueden administrar los puntos asignados
desde **Puntos**. Un punto nuevo guarda su medición inicial en el historial y
genera una alerta si el valor está fuera del rango normal. Para proteger la
trazabilidad, los puntos con mediciones históricas no se pueden eliminar. Esta
función usa Room sobre el archivo SQLite local existente.

Los formularios muestran errores por campo y las mediciones se validan fuera de
la interfaz. Al registrar una medición fuera de rango se puede habilitar una
notificación local desde el permiso de Android. Las acciones correctivas
admiten una foto desde la cámara o la galería; la imagen se copia al almacenamiento
privado de la aplicación y su ubicación se conserva con la acción en SQLite.
Los datos existentes se mantienen mediante la migración de base de datos.

## Ejecutar

Abre en Android Studio la carpeta raíz que contiene `settings.gradle.kts` y
sincroniza el proyecto con Gradle. Android Studio debe tener instalado el SDK
indicado por `compileSdk`; la ruta local se configura en `local.properties`,
archivo ignorado por Git. También puedes generar el APK de depuración desde
PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

El APK se genera en `app\build\outputs\apk\debug\app-debug.apk`.

La compilación Debug se conecta por defecto a `http://10.0.2.2:8080/`, la
dirección del equipo anfitrión desde el emulador. Para iniciar la API local, sigue las
instrucciones de MySQL del repositorio del backend y ejecuta
`.\mvnw.cmd spring-boot:run` desde ese repositorio.

## APK firmado

- [Descargar el APK de evaluación por USB](entrega/MedicionCloro-USB.apk)
- [Suma SHA-256 del APK](entrega/MedicionCloro-USB.apk.sha256)

La variante de evaluación por USB se conecta al backend local mediante ADB.
Con la API levantada en el puerto 8080 y un Android conectado con depuración USB
autorizada, instala el APK y redirige el puerto desde el mismo equipo que ejecuta
el backend. `adb` está en `platform-tools` del SDK de Android.

```powershell
adb devices -l
adb reverse tcp:8080 tcp:8080
adb install -r .\entrega\MedicionCloro-USB.apk
```

El APK de evaluación usa el identificador
`com.example.medicindecloroenlnea.usb` para poder coexistir con el APK Debug.
Usa datos de demostración al verificar el flujo local por USB.

Para generar y verificar el APK firmado desde PowerShell en Windows:

```powershell
.\scripts\Generar-ApkFirmado.ps1
```

El script genera `build/entrega/MedicionCloro-USB.apk`, comprueba la firma con
`apksigner` y escribe su archivo SHA-256. En la primera ejecución crea
`.signing/cloro-eft.jks` y protege su contraseña con DPAPI de Windows. Las
siguientes ejecuciones reutilizan la firma con el mismo usuario de Windows.
Conserva ambos archivos de `.signing/` como respaldo privado.

Para un APK que se conecta a un backend publicado por HTTPS y funciona sin
redirección USB, indica la URL de ese servidor al compilar:

```powershell
.\scripts\Generar-ApkFirmado.ps1 -ApiUrl 'https://tu-servidor/'
```

Ese comando genera `build/entrega/MedicionCloro.apk`. Conserva la misma clave
privada para próximas actualizaciones.

## Cobertura de pruebas unitarias

```powershell
.\gradlew.bat :app:verificarCoberturaLogica
```

La tarea genera el informe JaCoCo de Android y exige al menos el 80 % de
cobertura de líneas en los paquetes de dominio, ViewModels y repositorios.
El informe completo de la variante Debug se genera en
`app/build/reports/coverage/test/debug/index.html`.

La verificación de entrega registró 88,05 % de cobertura (1.068 de 1.213 líneas).
También pasaron 36 pruebas unitarias de Android, cuatro pruebas instrumentadas
en Android 16 y 16 pruebas del backend.

## Entrega en AVA

El equipo entrega los enlaces de código fuente y el APK firmado en la actividad
grupal. Cada integrante completa su formulario individual con nombre completo,
número de equipo y el nombre **Medición de cloro en línea**. La entrega está
prevista para el **17 de diciembre**.
