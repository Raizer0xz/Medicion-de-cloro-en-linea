# Validación integral Android y PWA — 17 de diciembre de 2026

Proyecto de Omar Piña y Bastián Flores. Rama de trabajo `qa/validacion-integral-2026-12-17`, basada en `qa/cierre-pruebas-2026-12-17`. La entrega y las ramas personales se conservan.

> Actualización posterior en [revisiones y pruebas pendientes](QA_REVISIONES.md).

## Resultados

| Prueba | Resultado |
|---|---|
| Android `:app:check` | 44/44 unitarias, Lint sin errores y 30 advertencias |
| JaCoCo Android | 93/96 líneas del dominio (96,88 %), 234/5066 líneas globales (4,62 %) |
| Android instrumentadas | Compilación aprobada. El emulador no completó el arranque en 600 segundos |
| PWA `npm test` | 13/13 aprobadas |
| PWA `npm run build` | Aprobado con URL HTTPS local de ensayo |
| Navegador Chromium, HTTPS, API Spring y MySQL 8.4.13 | Cuatro roles aprobados con datos sintéticos |
| Backend Maven `verify` | 30/30 aprobadas. JaCoCo 91,69 % de líneas y 59,23 % de ramas |

La ejecución de navegador comprueba acceso rechazado con contraseña incorrecta, navegación y permisos por rol. En operario se prueban validación de cloro, GPS simulado, temperatura, almacenamiento IndexedDB, recarga sin conexión y sincronización sin duplicar la lectura. Se prueban edición de una lectura normal, exportación CSV, foto local y foto de perfil, teléfono, acción correctiva y cierre por supervisor, y alta de granja y trabajador por jefatura. Auditor tiene interfaz de solo lectura y la API rechaza su escritura con 403.

Se corrigió el formulario de medición que se mostraba al auditor pese al rechazo de la API. La prueba de navegador comprueba ambas capas.

Se añadieron pruebas de contrato para edición, acciones correctivas, cierre de alertas, credenciales y puntos. Las pruebas del repositorio de demostración verifican la separación de granjas e historiales y la relación de alertas con puntos.

## Android instrumentado

Se instaló el SDK y se compiló el paquete de pruebas instrumentadas. Android 30 se intentó iniciar mediante emulación por software en un entorno sin KVM. El arranque superó el límite de 600 segundos y se detuvo el emulador. Las pruebas instrumentadas no se ejecutaron. Se deben repetir en un dispositivo o emulador con aceleración disponible.

## Reproducción

Con JDK 21, Android SDK y un dispositivo o emulador disponible

```powershell
.\gradlew.bat :app:check :app:assembleDebugAndroidTest :app:jacocoDomainRulesReport :app:jacocoDebugUnitTestReport
.\gradlew.bat :app:connectedDebugAndroidTest
cd pwa
npm ci
npm test
$env:VITE_API_BASE_URL="https://localhost"
npm run build
```

Para la prueba de navegador se necesita Python con Playwright y Chromium, una API con base aislada y el perfil de examen con cuatro cuentas ficticias. La PWA y la API deben estar disponibles bajo el mismo origen HTTPS local. Configura `CLORO_E2E_URL`, `CLORO_E2E_PASSWORD` y `CLORO_E2E_ALLOW_WRITES=synthetic-local`, luego ejecuta `python scripts/e2e-browser.py` desde `pwa`. La contraseña se establece de forma segura en el entorno. `CLORO_E2E_BROWSER` permite indicar un Chromium instalado y `CLORO_E2E_INSECURE_LOCAL_CERT=1` admite un certificado local de ensayo. Esta prueba crea datos sintéticos y no debe ejecutarse sobre datos reales.

## Pendientes y límites

- Dispositivos físicos Android, iPhone y tablet, junto con la sincronización por Wi-Fi y la firma de la APK final, requieren comprobarse en el equipo de entrega. La APK firmada previamente documentada se conserva sin cambios.
- Docker Compose no se ejecutó en este entorno. Se probó la API con MySQL local aislado.
- Correo y WhatsApp ofrecen apertura y confirmación manual desde la interfaz. La recepción real requiere los dispositivos y destinatarios autorizados.
- La edición actual conserva la fecha y los datos de terreno, pero no se encontró un historial inmutable de versiones de cada edición en el backend revisado. Si la pauta exige esa auditoría, falta implementarla y validarla.
- La defensa individual y el cumplimiento de la pauta deben verificarlos los integrantes y el profesor. La nota depende de la evaluación.

[Informe anterior](../cierre-pruebas-2026-12-17/QA_PRUEBAS.md) · [Backend QA](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/qa/cierre-pruebas-2026-12-17)
