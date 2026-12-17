# Medición de cloro · Evaluación Android

## Probar el APK firmado

[Descargar Cloro-Original-USB.apk](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/raw/refs/heads/entrega/original-pc/entrega/Cloro-Original-USB.apk)

Esta variante usa el código de esta rama, con identificador propio para instalarse junto al kit. Requiere Android 8 o superior. El teléfono se conecta por USB a la API local. Solo se admite HTTP sin cifrar para la dirección de bucle local.

1. Arranca el [backend original](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/original-pc) y comprueba que su ruta de salud responda.
2. Activa la depuración USB en el teléfono, autoriza el PC y ejecuta desde la raíz del proyecto con Android Platform Tools en PATH:

```powershell
adb -d reverse tcp:8080 tcp:8080
adb -d install -r entrega/Cloro-Original-USB.apk
```

Si la API del PC usa 8081, cambia solo el segundo puerto de la redirección. En una instalación nueva crea primero una cuenta local con datos ficticios. El inicio de sesión local por sí solo no demuestra la conexión remota.

## Pruebas y alcance de la cobertura

Se ejecutaron 26 pruebas JVM de debug, sin errores, fallos ni omisiones. Una es la prueba de ejemplo de Android. Las ocho pruebas de [FlujoMedicionTest](../app/src/test/java/com/example/medicindecloroenlnea/FlujoMedicionTest.kt) cubren límites de cloro, errores de registro, asociación de acciones y coherencia entre granjas, alertas e historial mediante un repositorio simulado. Estas pruebas no ejercitan MySQL, el dispositivo ni el transporte HTTP real.

| Alcance medido con JaCoCo 0.8.14 | Líneas cubiertas | Cobertura |
|---|---:|---:|
| Paquete completo de dominio `domain.model` | 129 de 130 | 99,23 % |
| Dominio, datos y ViewModels | 180 de 2161 | 8,33 % |
| Todas las clases Kotlin compiladas de la app analizadas | 180 de 3867 | 4,65 % |

El umbral del 80 % se supera únicamente en el dominio. El segundo alcance incluye persistencia, clases de Room y acceso remoto. Las cifras son líneas de los paquetes del XML de JaCoCo. El informe también incluye las clases sin ejecución.

[Resultados por clase](jacoco.csv) · [Informe completo XML](jacoco.xml)

Para reproducir con Java 21, SDK 37 y acceso a Maven Central, ejecuta desde la raíz:

```powershell
powershell -File .\entrega\Medir-Cobertura.ps1
```

Abre `build/cobertura/html/index.html`. El script comprueba el umbral del paquete de dominio y publica las métricas de todas las clases en el informe local.

## Compilación y firma

La variante `usb` se define en [app/build.gradle.kts](../app/build.gradle.kts). Para compilarla define en tu entorno local `CLORO_STORE_FILE` con la ruta de tu almacén JKS y `CLORO_STORE_PASSWORD` con su contraseña. Usa el alias `examen` y la misma contraseña para la clave. El almacén privado se guarda fuera del repositorio. Una firma distinta requiere una instalación independiente.

```powershell
.\gradlew.bat :app:assembleUsb
apksigner verify --verbose app/build/outputs/apk/usb/app-usb.apk
```
