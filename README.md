# Medición de cloro en línea

Aplicación académica para el proyecto de medición de cloro en línea.

## Entrega para evaluación

- [Descargar APK firmado para pruebas por USB](entrega/Cloro-Original-USB.apk)
- [Instalación, firma y resultados de las pruebas](entrega/README.md)
- [Backend de la misma entrega](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/original-pc)

## Flujo actual

1. Crea una cuenta con datos ficticios desde la pantalla de inicio de sesión.
2. Revisa el resumen del registro y pulsa **Ir al inicio**.
3. Usa la barra inferior o el menú lateral para navegar entre **Puntos**,
   **Alertas** y **Perfil**.
4. Inicia sesión con el correo y la contraseña usados al crear la cuenta.

La app conserva sus datos en SQLite y funciona localmente aunque no haya
conexión. El registro e inicio de sesión de operarios también se envían al
backend; las mediciones se guardan primero en el dispositivo y se sincronizan
cuando hay conexión. Las cuentas locales de jefatura/supervisión y las acciones
correctivas con sus fotografías permanecen en el dispositivo.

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
