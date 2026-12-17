# Cierre de pruebas Android y PWA — 17/12/2026

Base de integración Android/PWA: `61cb500` en `entrega/final-equipo-eft`.
Rama de revisión: `qa/cierre-pruebas-2026-12-17`. El código de la aplicación Android y sus archivos de firma versionados permanecen sin cambios.

## Cambios y resultados

- Se añaden tres pruebas unitarias en `CuentaRemotaFlujoTest.kt` para reconfirmar la identidad antes de generar el código de recuperación, impedir su generación si falla el acceso y comprobar el envío de la recuperación. Usan una API falsa en memoria.
- Se añaden tres casos en `pwa/scripts/measurements.test.mjs` para reintentos si falla la eliminación de la cola, límites ambientales y clasificación de respuestas HTTP.
- Android `:app:check` aprobado. 36/36 pruebas unitarias, 0 fallos y 0 omitidas. Lint con 0 errores y 30 advertencias en esta ejecución sin conexión.
- JaCoCo Android, líneas de reglas de dominio 93/96 (96,88 %). El informe global de pruebas unitarias cubre 159/5066 líneas (3,14 %). Las pruebas de interfaz instrumentadas no forman parte de esa cifra.
- `:app:assembleDebugAndroidTest` compiló el paquete de pruebas instrumentadas. No se ejecutó en dispositivo ni emulador en esta revisión.
- PWA `npm test`: 13/13, sin fallos. `npm run build`: aprobado con URL de API de ejemplo. No se verificó conexión física con esa URL.
- Backend de la entrega revisada: ver [rama QA backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/qa/cierre-pruebas-2026-12-17).

## Evidencia y límites

La APK Wi-Fi final firmada y su huella se documentan en [el informe previo](../cierre-2026-12-16/INFORME_FINAL_EFT.md). El binario final está descrito como guardado localmente y no se volvió a firmar en esta revisión. Las APK USB y Wi-Fi rastreadas en GitHub tienen firma v2 válida y corresponden a versiones anteriores. La prueba física registrada en [el informe Wi-Fi](../../resultados-wifi-eft.md) cubre el inicio de sesión y el panel en iPhone. La sincronización física completa entre dispositivos con la versión final requiere evidencia adicional.

## Reproducción

Desde la raíz Android, con JDK 21 y SDK configurado:

```powershell
.\gradlew.bat :app:check :app:assembleDebugAndroidTest :app:jacocoDomainRulesReport :app:jacocoDebugUnitTestReport
cd pwa
npm ci
npm test
npm run build
```

Con un dispositivo o emulador autorizado, ejecutar `:app:connectedDebugAndroidTest` y conservar su reporte. Para una demostración física, verificar con la misma API y registrar los dispositivos, el SHA y el recorrido probado. No publicar claves de firma ni contraseñas.

La pauta requiere además demostraciones individuales. Los resultados automatizados no determinan una nota.
