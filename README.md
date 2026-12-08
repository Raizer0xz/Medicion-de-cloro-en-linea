# Medición de cloro en línea

Aplicación académica para el proyecto de medición de cloro en línea.

## Flujo actual

1. Crea una cuenta con datos ficticios desde la pantalla de inicio de sesión.
2. Revisa el resumen del registro y pulsa **Ir al inicio**.
3. Usa la barra inferior o el menú lateral para navegar entre **Puntos**,
   **Alertas** y **Perfil**.
4. Inicia sesión con el correo y la contraseña usados al crear la cuenta.

La app conserva sus datos en SQLite y funciona localmente aunque no haya
conexión. El registro e inicio de sesión de operarios también se envían al
backend; las mediciones se guardan primero en el dispositivo y se sincronizan
cuando hay conexión. Las acciones correctivas y los cierres de alertas también
se envían al backend cuando hay una sesión válida y conectividad. Las fotos de
las acciones permanecen en el dispositivo. Para cerrar una alerta, el usuario
debe tener una cuenta backend con rol `SUPERVISOR` o `JEFATURA`; el registro
público solo crea operarios.

La sincronización remota de acciones requiere que la alerta se haya generado a
partir de una medición sincronizada con el backend. Las alertas incluidas como
datos locales de demostración no existen necesariamente en el backend.

## Ejecutar

Abre el proyecto en Android Studio o genera el APK de depuración desde PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
```

El APK se genera en `app\build\outputs\apk\debug\app-debug.apk`.

## Conexión con el backend

Retrofit usa `http://10.0.2.2:8080/` por defecto, que corresponde al backend
ejecutándose en el mismo computador cuando se usa el emulador Android. En un
teléfono físico conectado a la misma red Wi-Fi, configura la IP local del
computador en `%USERPROFILE%\.gradle\gradle.properties`:

```properties
API_BASE_URL=http://192.168.1.100:8080/
```

Reemplaza la IP de ejemplo por la del computador y vuelve a compilar/ejecutar la
app. El teléfono debe poder alcanzar el puerto 8080 y el firewall debe permitir
la conexión. El tráfico HTTP sin cifrar se habilita solo para la variante
`debug`; para producción se debe configurar HTTPS.

La implementación de Clientes usada en la parcial 3 se conserva como referencia
en `docs/referencia/parcial-3-clientes/`; no forma parte del flujo activo.
