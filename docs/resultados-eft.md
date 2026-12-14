# Resultados de verificación del EFT

Los resultados se obtuvieron de los reportes generados por Gradle y Maven el 12 y 14 de diciembre de 2026. Cada variante de Android tiene su propia suite y alcance de cobertura.

| Componente | Resultado | Cobertura JaCoCo de líneas |
| --- | --- | --- |
| Android `feat/omar-ios-pwa` | 21 pruebas unitarias aprobadas. Compilación Debug y lint aprobados, con 0 errores y 40 advertencias. | Dominio 96,63 % (86/89). Global, solo unitarias, 2,46 % (116/4.708). |
| Android de evaluación USB, `feat/cobertura-eft` | 40 pruebas unitarias aprobadas. Firma APK v2 y SHA-256 comprobados. | Lógica seleccionada 86,17 % (1.109/1.287). Global, solo unitarias, 28,75 % (1.262/4.390). |
| API REST, `feat/omar-correcciones-eft` | 22 pruebas aprobadas en H2, incluidas las de integración de roles, granjas y empresas. | 91,78 % (726/791). Umbral configurado de 80 % aprobado. |
| PWA | `npm run build` aprobó la comprobación UTF-8, TypeScript y Vite. | La PWA carece de una suite automatizada de cobertura. |

La ejecución instrumentada más reciente de la rama Android de Omar se interrumpió al perder la conexión ADB con el emulador. Una ejecución anterior registró 25 casos aprobados. La copia USB conserva una ejecución instrumentada histórica de 5 casos. El repositorio conserva las suites para repetirlas con un dispositivo conectado.

La prueba previa en iPhone físico cubrió el inicio de sesión y la visualización del panel. La validación física de la versión actual y la sincronización simultánea siguen pendientes. Las migraciones nuevas requieren comprobación independiente en MariaDB QA. Los 13 indicadores se detallan en el [informe de rúbrica](../INFORME_RUBRICA.md).

Informes JaCoCo consultables: [dominio Android](cobertura/android-dominio.xml), [unitarias Android](cobertura/android-unitarias.xml), [unitarias Android USB](cobertura/android-usb-unitarias.xml) y [backend](cobertura/backend.xml). Se retiraron los identificadores de las sesiones de ejecución.

## Reproducir

| Componente | Comando | Salida principal |
| --- | --- | --- |
| Android, rama Omar | `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:jacocoDomainRulesVerification :app:jacocoDebugUnitTestReport :app:assembleDebug` | `app/build/reports/jacoco/` |
| Android, USB | `gradlew.bat :app:assembleDebug :app:verificarCoberturaLogica :app:lintDebug` | `app/build/reports/coverage/test/debug/` |
| Android, instrumentadas | `gradlew.bat :app:connectedDebugAndroidTest` | `app/build/reports/androidTests/connected/debug/` |
| API REST | `mvnw.cmd -B verify` | `target/site/jacoco/` y `target/surefire-reports/` |
| PWA | `npm ci` y `npm run build` desde `pwa/`, con la URL HTTPS según el manual | `pwa/dist/` |
