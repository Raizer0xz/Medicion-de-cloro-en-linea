# Resultados de verificación del EFT

## Validación previa a la publicación de las ramas de entrega

El 14 de diciembre de 2026 se comprobaron las revisiones base
`600392a` de Android/PWA, `5c3e2ef` del backend y `53dd524` del código USB.
Compilaron Android Debug, Release y el APK de instrumentación. Pasaron Lint,
las unitarias Android, el control de cobertura de dominio, la compilación
TypeScript/Vite de la PWA y `mvnw.cmd -B -o verify` del backend. La copia USB
pasó `assembleDebug` y su control de cobertura lógica de 86,17 %. El APK USB
se verificó con `apksigner` y su SHA-256 coincide con el archivo entregado.
Se comprobó también que el parche USB se aplica a su commit base.

Las pruebas instrumentadas requieren un Android operativo. La nueva entrega
documenta su compilación y los resultados locales anteriores de ADB.

Los resultados se obtuvieron de los reportes generados por Gradle y Maven el 12 y 14 de diciembre de 2026. Cada variante de Android tiene su propia suite y alcance de cobertura.

| Componente | Resultado | Cobertura JaCoCo de líneas |
| --- | --- | --- |
| Android `feat/omar-ios-pwa` | 21 pruebas unitarias aprobadas. Compilación Debug y lint aprobados, con 0 errores y 40 advertencias. | Dominio 96,63 % (86/89). Global, solo unitarias, 2,46 % (116/4.708). |
| Android de evaluación USB, `feat/cobertura-eft` | 40 pruebas unitarias aprobadas. Firma APK v2 y SHA-256 comprobados. | Lógica seleccionada 86,17 % (1.109/1.287). Global, solo unitarias, 28,75 % (1.262/4.390). |
| API REST, `feat/omar-correcciones-eft` | 22 pruebas aprobadas en H2, incluidas las de integración de roles, granjas y empresas. | 91,78 % (726/791). Umbral configurado de 80 % aprobado. |
| PWA | `npm run build` aprobó la comprobación UTF-8, TypeScript y Vite. | La PWA carece de una suite automatizada de cobertura. |

La suite instrumentada de la rama de Omar compiló. El emulador conectado agotó
el tiempo al consultar su nivel de API. En el último intento, el AVD
`Small_Phone` apareció en el servidor ADB aislado, pero Android no confirmó
el fin del arranque en tres minutos. Una ejecución anterior registró 25 casos
aprobados. La copia USB conserva una ejecución instrumentada histórica de
5 casos. Falta repetir la suite en un dispositivo operativo.

La prueba previa en iPhone físico cubrió el inicio de sesión y la visualización del panel. La validación física de la versión actual y la sincronización simultánea siguen pendientes. Los 13 indicadores se detallan en el [informe de rúbrica](../INFORME_RUBRICA.md).

Las migraciones V1–V5 pasaron en un contenedor MariaDB aislado. El caso usó
dos granjas ficticias con nombres de 120 caracteres que solo diferían en el
último carácter y una tercera granja con empresa asignada previamente. Incluso
al repetir V3, las dos granjas recibieron empresas distintas, la tercera
conservó su empresa y se preservaron los usuarios, la medición y las
asignaciones. Falta verificar la restauración del respaldo autorizado antes de
migrar los datos de evaluación.

Informes JaCoCo consultables: [dominio Android](cobertura/android-dominio.xml), [unitarias Android](cobertura/android-unitarias.xml), [unitarias Android USB](cobertura/android-usb-unitarias.xml) y [backend](cobertura/backend.xml). Se retiraron los identificadores de las sesiones de ejecución.

El 14 de diciembre, tras cambiar de Wi‑Fi, la API, la PWA, el manifiesto y el service worker respondieron HTTP 200 desde el computador anfitrión. La API informó `UP` y aceptó el preflight CORS del origen PWA. Se verificó TLS con la CA de QA. Android compiló el APK Debug para la nueva URL LAN y `apksigner` confirmó firma de depuración v2. La configuración de Compose se validó sin aprovisionar servicios externos. La prueba en dispositivos físicos quedó pendiente.

`gradlew.bat :app:assembleRelease` completó la compilación y el control
`lintVitalRelease` de la rama Android de Omar. El resultado local es
`app-release-unsigned.apk`, cuyo manifiesto excluye la configuración de red
de depuración. El APK USB de evaluación conserva su firma v2 verificada y los
siete PDF coinciden byte por byte con los archivos del commit publicado. El
APK de distribución con la URL pública se compila y firma cuando se disponga
de esa dirección.

## Reproducir

| Componente | Comando | Salida principal |
| --- | --- | --- |
| Android, rama Omar | `gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:jacocoDomainRulesVerification :app:jacocoDebugUnitTestReport :app:assembleDebug` | `app/build/reports/jacoco/` |
| Android, USB | `gradlew.bat :app:assembleDebug :app:verificarCoberturaLogica :app:lintDebug` | `app/build/reports/coverage/test/debug/` |
| Android, instrumentadas | `gradlew.bat :app:connectedDebugAndroidTest` | `app/build/reports/androidTests/connected/debug/` |
| API REST | `mvnw.cmd -B verify` | `target/site/jacoco/` y `target/surefire-reports/` |
| PWA | `npm ci` y `npm run build` desde `pwa/`, con la URL HTTPS según el manual | `pwa/dist/` |
