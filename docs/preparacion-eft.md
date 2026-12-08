# Preparación para el EFT

## Perfiles de acceso

| Rol | Permisos |
|---|---|
| Operario | Registrar mediciones y actualizarlas en la API. No puede administrar puntos ni acciones correctivas. |
| Supervisor | Consultar y registrar/actualizar mediciones; registrar acciones correctivas y cerrar alertas. |
| Jefatura | Permisos de supervisión, administración de puntos y eliminación de mediciones. |
| Auditor | Consultar puntos, mediciones y alertas, sin modificar datos. |

El registro público solo permite crear cuentas Operario o Auditor; Supervisor y Jefatura deben asignarse mediante el proceso autorizado de la empresa. El backend aplica los permisos aunque se invoquen los endpoints directamente.

La app móvil todavía no presenta una acción para editar una medición existente: el backend ya autoriza el `PUT` para Operario, Supervisor y Jefatura, pero el flujo Android actualmente registra mediciones nuevas. No presentar esa edición como funcionalidad móvil durante la defensa hasta agregarla.

## API pública y ubicación del clima

La pantalla Puntos consulta Open-Meteo para mostrar temperatura, humedad, precipitación y condición actual. No requiere una API key. La ubicación se configura manualmente con latitud y longitud de la granja y se guarda en las preferencias privadas de la app; no se consulta ni almacena el GPS del teléfono.

La prueba del endpoint se realizó con coordenadas de ejemplo de Santiago. Para la demostración, configuren las coordenadas reales de la granja desde la tarjeta **Clima de la granja**.

## Pruebas y cobertura

Backend:

```powershell
.\mvnw.cmd verify
```

`verify` ejecuta las pruebas y el control JaCoCo de cobertura de líneas del 80 %.

Android:

```powershell
.\gradlew.bat :app:check :app:jacocoAllTestsReport :app:jacocoDomainRulesReport
```

- `jacocoAllTestsReport` combina las pruebas unitarias y las instrumentadas; estas últimas requieren un dispositivo Android conectado con depuración USB.
- El reporte global se genera en `app/build/reports/jacoco/jacocoAllTestsReport/html/index.html`.
- Las reglas de dominio (validaciones, rangos de cloro, permisos y coordenadas/clima) tienen un control separado del 80 % y su reporte queda en `app/build/reports/jacoco/jacocoDomainRulesReport/html/index.html`.
- En la última ejecución, las reglas de dominio alcanzaron **96,63 % (86/89 líneas)** y pasaron su control del 80 %. El reporte global alcanzó **53,9 % (2234/4145 líneas)**; si la pauta exige 80 % en toda la app, aún faltan cubrir al menos **1082 líneas**. Las 21 pruebas instrumentadas pasaron en el Moto G9 Play.

## APK release firmado

La compilación release se genera en `app/build/outputs/apk/release/app-release-unsigned.apk` si no hay propiedades locales de firma. La configuración admite estas propiedades de Gradle:

```properties
RELEASE_STORE_FILE=C:\\ruta-local\\release-key.jks
RELEASE_STORE_PASSWORD=<solo-local>
RELEASE_KEY_ALIAS=<solo-local>
RELEASE_KEY_PASSWORD=<solo-local>
```

Mantener el keystore y sus contraseñas fuera del repositorio. Después de configurar la firma, generar y verificar el APK con:

```powershell
.\gradlew.bat :app:assembleRelease
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0\apksigner.bat" verify --verbose app\build\outputs\apk\release\app-release.apk
```

El archivo existente `app/release/app-release.apk` estaba firmado antes de estos cambios y no se reemplazó. No usarlo como evidencia de que la nueva versión ya está firmada.
