# Medición de cloro en línea

Aplicación académica para el proyecto de medición de cloro en línea.

## Entrega EFT DSY1105

- [Android y PWA para iPhone y tablet](pwa/README.md)
- [Rama de entrega y manual técnico de la API REST](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/omar-eft-2026-12-14)
- [APK firmado de evaluación por USB e instrucciones](entrega/README.md)
- [Resultados de pruebas y cobertura](docs/resultados-eft.md)
- [Informe de los 13 indicadores](INFORME_RUBRICA.md)
- [Siete guías de defensa](DEFENSA_FINAL_OMAR)
- [Aportes de Omar y enlaces a los commits](CONTRIBUCIONES_OMAR.md)
- [Comparación de ramas y preparación de la integración](docs/integracion-eft.md)
- [Preparación de alojamiento HTTPS](infra/eft)
- [Actividades y evidencias para el tablero nuevo de Trello](docs/trello-nuevo-eft.md)

Para la PWA, configura una API HTTPS alcanzable desde el dispositivo siguiendo
su manual. Inicia sesión con una cuenta de evaluación, elige la granja y el
punto, registra una medición válida y confirma que aparece en **Historial**.
El calendario permite filtrar por fechas de medición. La agenda de tareas
asignadas no forma parte de la entrega actual.

## Flujo actual

1. Crea una cuenta con datos ficticios desde la pantalla de inicio de sesión.
2. Revisa el resumen del registro y pulsa **Ir al inicio**.
3. Usa la barra inferior o el menú lateral para navegar entre **Puntos**,
   **Alertas** y **Perfil**.
4. Inicia sesión con el correo y la contraseña usados al crear la cuenta.

La app conserva sus datos en SQLite y funciona localmente aunque no haya
conexión. Si el servidor está disponible, el inicio de sesión actualiza el rol y
las granjas autorizadas. El registro público permite Operario o Auditor. Las
mediciones se guardan primero en el dispositivo y se sincronizan
cuando hay conexión. Las acciones correctivas y los cierres de alertas también
se envían al backend cuando hay una sesión válida y conectividad. Las fotos de
las acciones permanecen en el dispositivo. Para cerrar una alerta, el usuario
debe tener una cuenta backend con rol `SUPERVISOR` o `JEFATURA`; el registro
público no asigna esos permisos.

La sincronización remota de acciones requiere que la alerta se haya generado a
partir de una medición sincronizada con el backend. Las alertas incluidas como
datos locales de demostración no existen necesariamente en el backend.

Al abrir el historial de un punto con una sesión en el servidor, la app
consulta `GET /api/v1/mediciones?puntoId=<id>`. Espera una lista de lecturas
con `id`, `puntoId`, `nivelCloroMgL` y `fechaHora` en formato ISO-8601.
Las lecturas recibidas se conservan en SQLite y las ediciones locales pendientes
se preservan hasta su sincronización.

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
la conexión. Para `release`, configura `RELEASE_API_BASE_URL` con la URL HTTPS
del servidor, incluida la barra final. Si no se configura una URL HTTPS, el APK
release funciona en modo local.

Las lecturas automáticas de demostración se pueden habilitar en `debug` con
`-PDEMO_MEDICIONES=true`. La app las conserva localmente.

La implementación de Clientes usada en la parcial 3 se conserva como referencia
en `docs/referencia/parcial-3-clientes/`; no forma parte del flujo activo.
