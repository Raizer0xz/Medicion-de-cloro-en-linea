# Medición de cloro · Validación Android

## Medir la cobertura de la entrega

Con Java 21, Android SDK 37 y un único teléfono o emulador autorizado,
ejecuta desde la raíz del proyecto en PowerShell.

```powershell
.\entrega\Medir-Cobertura.ps1
```

El script usa el identificador de pruebas `.qa.originalpc`. Gradle instala y
retira esa variante. Mantén el teléfono desbloqueado. Las pruebas usan cuentas
ficticias, SQLite, Room y respuestas HTTP simuladas. Las fotos de prueba se
generan en memoria. No se requiere iniciar una base de datos de producción.

El script comprueba el 80 % de líneas globales combinando pruebas JVM e
instrumentadas y verifica por separado las reglas de dominio. Abre
`app/build/reports/jacoco/jacocoAllTestsReport/html/index.html` para ver el
detalle. Con `-SoloUnitarias` se omite el teléfono y se comprueba únicamente
el umbral de dominio.

Los archivos `jacoco.xml` y `jacoco.csv` previos a la nueva medición corresponden a la ejecución histórica de `38e0fbe`.

## APK USB anterior

El [APK firmado anterior](Cloro-Original-USB.apk) corresponde a la versión
`38e0fbe`, previa a la integración de QA. Para probar los cambios actuales
compila desde el código de esta rama. La variante USB requiere Android 8 o
superior y usa el identificador independiente `.originalusb`.

Con el [backend original](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/original-pc)
en el puerto 8080 y el celular autorizado, ejecuta `adb -d reverse tcp:8080 tcp:8080`.
Si la API usa 8081, cambia únicamente el segundo puerto.

## Compilación y firma

Para generar la variante USB firmada configura en el entorno local
`CLORO_STORE_FILE` y `CLORO_STORE_PASSWORD` para el almacén JKS con alias
`examen`. La clave debe tener la misma contraseña que el almacén.
Mantén el almacén y sus credenciales fuera del repositorio.

```powershell
.\gradlew.bat :app:assembleUsb
apksigner verify --verbose app/build/outputs/apk/usb/app-usb.apk
adb -d install -r app/build/outputs/apk/usb/app-usb.apk
```
