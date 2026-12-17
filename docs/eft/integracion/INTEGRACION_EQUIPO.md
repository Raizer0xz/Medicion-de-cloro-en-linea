# Integración EFT — Omar Piña y Bastián Flores

17/12/2026, corte de revisión de ramas publicadas. Rama común: `entrega/final-equipo-eft` en Android/PWA y backend; estado **candidato de integración, pendiente de verificación completa en el PC**.

## Selección y preservación

| Repositorio | Base de entrega de Omar | Cierre Bastián ya incluido | Kit Bastián | Copia original preservada |
|---|---|---|---|---|
| Android/PWA | 88dde2c | 8af2848 | 96dc56b | 37a68a2 |
| Backend | b9be6aa | ef2a520 | 14595ad | 410ea26 |

Comparación comprobada: el cierre del 15/12 de Bastián es ancestro de ambas bases. El kit añade una guía USB y en backend un ZIP compilado anterior; las guías se adaptan a la entrega común. No se sustituye el árbol por `entrega/original-pc`: parte de un historial anterior y cambiaría MySQL por MariaDB. Sus variantes de edición remota de perfil, cuentas y pruebas se revisaron: la entrega base ya tiene administración remota, edición de perfil mediante UsuarioViewModel, recuperación, roles y pruebas de CuentaRemota; copiar los archivos completos eliminaría validaciones/estado recientes. Se conserva todo el trabajo en sus ramas de origen. 

El backend usa MySQL Connector/J y JDBC mysql; Compose declara mysql:8.4. Android usa Room/SQLite local y PWA IndexedDB para trabajar sin señal; sus datos sincronizan con la misma API, que utiliza MySQL. H2 es solo el motor de las pruebas Maven.

## Recuperación de pruebas

Se preservan en `pruebas-historicas/` los cinco archivos exactos de `feat/cobertura-eft` (dc3d54c), como texto de referencia, sin compilarlos automáticamente. Esa rama contiene un repositorio remoto diferente (`CloroRemotoRepository`), modelos y constructores incompatibles, y dependencias de Mockito/coroutines-test que no declara la entrega actual. Incorporarlos íntegros rompería el build.

Se recupera un grupo compatible de cuatro casos del contrato HTTP mediante `CloroApiContratoTest.kt`: login, clave idempotente y fecha, rutas de historial/granjas, y edición de perfil. Usa Retrofit/JUnit/Gson/Okio ya presentes; no realiza red real. **Compilación y ejecución Gradle pendientes**. Los casos restantes de ViewModels y persistencia quedan archivados para adaptación incremental; no se suman al número de pruebas aprobadas.

PWA: impedir encolar identificadores de punto inexistentes por formato (ausentes, no positivos, no enteros o fuera de rango seguro) y exigir confirmación con ID válido antes de quitar una lectura de la cola.

## Resultados reales

- Históricos (16/12): Android 29 unitarias y 28 instrumentadas, backend 28, PWA 9; 94/94 del código probado 6182b19 y 6a46445. JaCoCo backend 91,41 % líneas. [Informe previo](../cierre-2026-12-16/INFORME_FINAL_EFT.md).
- Revalidación de esta integración en Node.js 24.24.0: PWA 10/10, mDNS unitarias 3/3, total 13 aprobadas, cero fallos; prueba de mDNS sobre red física omitida. Ejecución de los archivos exactos de la copia de integración.
- Backend: cuatro pruebas nuevas del simulador de historial sobre datos ficticios aprobadas con Node 24; no sustituyen MySQL ni las 28 Maven.
- La verificación completa Maven, Gradle, PWA build, API/MySQL físico, APK firmado y defensa sigue pendiente; este entorno no dispone de Docker ni SDK Android ni Maven.

## Procedimiento de cierre

1. Abrir la [guía USB](../../../GUIA_USB_DUOC.md), usar copias nuevas y ejecutar `tools/Verificar-Entrega-Equipo.ps1` con las ramas comunes. No mezclar o sobrescribir main, develop ni ramas de los integrantes.
2. Ensayar conciliación MySQL en contenedor aislado (script backend `tools/Ensayar-ConciliacionMySQL.ps1`); comparar 880 históricas + 5 existentes = 885 y 4 alertas; verificar relaciones, reintento y rollback antes de aprobar cualquier importación.
3. Verificar los escenarios de los cuatro roles, validaciones, navegación, Room, sincronización sin duplicados, cámara y la misma base MySQL.
4. Regenerar artefactos USB/Wi-Fi y registrar firma/huella; probar físicamente Android, iPhone y tablet. No publicar respaldos, claves, cuentas ni certificados privados.
5. Publicar evidencias de los SHA finales y actualizar Trello; el ensayo oral exige participación de Omar y Bastián.

No se asigna nota ni se declara 100 % de la rúbrica antes de las verificaciones pendientes.
