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

## Resultados del 17 de diciembre de 2026

La ejecución completa del código de `c674e91` aprobó **56 pruebas unitarias y 50 instrumentadas** sin fallos ni omisiones. La medición final se hizo en un emulador Android con una instalación limpia. También se probaron los flujos de navegación e historial en un Motorola Moto G9 Play con Android 11.

| Alcance | Cubiertas | Cobertura |
|---|---:|---:|
| Líneas globales | 4394 de 5067 | 86,72 % |
| Ramas globales | 1417 de 2119 | 66,87 % |
| Líneas de las reglas de dominio | 96 de 96 | 100,00 % |
| Ramas de las reglas de dominio | 159 de 166 | 95,78 % |

La cobertura global anterior en QA fue de 2.823 de 5.066 líneas (55,72 %). Se mantuvieron las exclusiones de QA para R, BuildConfig y Manifest. Se miden todas las clases restantes, incluidas las pantallas y el código generado de Room. El total se toma del contador LINE del informe XML. Sumar las filas del CSV puede contar varias veces una línea compartida por clases compiladas. La medición del dominio usa la selección de clases de `jacocoDomainRulesReport`.

[XML global](jacoco.xml) · [CSV por clase](jacoco.csv) · [XML de reglas de dominio](jacoco-dominio.xml)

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
