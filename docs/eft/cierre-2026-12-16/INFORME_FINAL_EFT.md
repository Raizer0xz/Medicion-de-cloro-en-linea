# INFORME FINAL EFT — DSY1105

**Proyecto:** Medición de Cloro en Línea
**Equipo:** Omar Piña y Bastián Flores
**Corte:** 16-12-2026 (America/Santiago)
**Estado:** cierre técnico con evidencia automatizada; evaluación individual y ensayos físicos pendientes.

## Actualización de cierre verificada — 16/12/2026

Esta actualización sustituye las cifras y estados de publicación anteriores de este informe, cuyo contenido histórico se conserva a continuación.

- Android integrado: 29/29 pruebas unitarias y 28/28 instrumentadas, sin fallos, errores ni omisiones, EFT1612 (emulador). Build Debug, Lint y control de cobertura aprobados. Código probado: [6182b19](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/6182b19b07fee1ba5050ecdcbbdc355b52d1b392). [Informe publicado](REVALIDACION_ANDROID_PWA.md), commit a53a030.
- Backend integrado: 28/28 pruebas, sin fallos, errores ni omisiones; Maven verify aprobado, cobertura JaCoCo de líneas 91,41 %, instrucciones 88,25 %, ramas 57,59 %. Código probado 6a46445; commit de evidencia 5c1d800 agrega únicamente documentación. [Informe backend actualizado](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/blob/entrega/omar-eft-2026-12-14/docs/eft/cierre-2026-12-16/REVALIDACION_BACKEND.md).
- PWA integrada: 9/9 pruebas aprobadas; compilación TypeScript/Vite 8.4.2 aprobada (19 archivos UTF-8, 2263 módulos, 762 ms, Service Worker generado, 9 entradas precache). Se configuró la URL HTTPS local de QA `https://127.0.0.1:28443` únicamente mediante variable de entorno. La compilación no acredita conexión LAN física.
- Total de suites automatizadas de la versión integrada: 94/94 pruebas. Ambas ramas de entrega verificadas en GitHub; se conservaron los commits originales. Todas las publicaciones fueron fast-forward, sin fuerza.
- [Trello](https://trello.com/b/rDLKnuqC/) verificado: 48 tarjetas Hecho, 6 En proceso, 54 en total; la tarjeta de instrumentación Android quedó completada con informe y commit.
- APK Wi-Fi release de la copia integrada: generado y firma v2 verificada con una nueva clave académica de Omar; huellas SHA-256 registradas en la sección siguiente.
- Pendientes: pruebas físicas cruzadas, conciliación del historial MySQL en copia aislada, explicación individual de firma y modificación, explicación de validaciones/navegación/Room y ensayo con Bastián. No se certifica un 7,0 ni el 100 % de la rúbrica a partir de las pruebas automatizadas.

## APK Wi-Fi final firmado — evidencia del 16/12/2026

En la copia integrada Android `cierre-integrado-20261216-182140`, Omar ejecutó `:app:assembleWifi` y verificó el APK resultante con `apksigner verify --verbose --print-certs`. La salida de su terminal compartida el 16/12 muestra **APK FINAL FIRMADO Y VERIFICADO**. La copia integrada contiene la corrección [6182b19](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/6182b19b07fee1ba5050ecdcbbdc355b52d1b392) y la revalidación de pruebas [a53a030](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/commit/a53a030b39ee91e1dd89a6d4e8a66d7b6ff60ee5).

| Comprobación | Resultado |
|---|---|
| Variante | Wi-Fi (release) |
| Artefacto | `MedicionCloro-WiFi-Final.apk` |
| Firma APK v2 | Válida (true) |
| Firma v3/v3.1/v3.2/v4 | No presente (false) |
| Firmantes | 1 |
| Certificado | CN=Omar Pina Jorquera, OU=Duoc UC, C=CL |
| Algoritmo y tamaño | RSA 2048 bits |
| SHA-256 del APK | `FD9DC68D00989B395363D4521590706191156FE0FFEB73F867FDFBFE412D01F0` |
| SHA-256 del certificado | `edff7164c4018d4faf29e13084118b9f5515ceeae0665234e6b88472d0772ef7` |

El archivo se conservó en el escritorio local, carpeta `Cloro-EFT-Final-20261216-190651`. Esta evidencia registra la salida de compilación y verificación compartida por Omar; no se ha subido el binario nuevo a GitHub ni se ha comprobado su instalación en un dispositivo físico. La clave académica nueva es distinta de la anterior: no permite actualizar directamente una instalación del mismo identificador firmada con otro certificado. No se publica el keystore ni ninguna contraseña. No se modificó el código ni el historial de Bastián al registrar esta evidencia.

## Práctica guiada de modificación y pruebas — 16/12/2026, 19:26 Chile

Omar ejecutó, desde su terminal, un ejercicio de defensa en un worktree separado (`defensa-20261216-191808`) a partir de `6182b19`. Se modificó únicamente la regla de longitud mínima de nombre de 3 a 4 caracteres en `ValidacionUsuario.kt`, se conservó la codificación UTF-8 y se creó la suite local `DefensaNombreTest`.

| Caso verificado | Esperado | Resultado |
|---|---|---|
| Nombre Ana (3 caracteres) | Error por mínimo de 4 caracteres | Aprobado |
| Nombre Omar (4 caracteres) | Campo nombre sin error | Aprobado |

Se ejecutó `gradlew.bat :app:testDebugUnitTest --tests "*DefensaNombreTest"`. La salida final compartida muestra BUILD SUCCESSFUL en 44 s, 2 pruebas, 0 fallos, 0 errores, 0 omitidas y RESULTADO DEFENSA: 0. El cambio y la suite son solamente de práctica y no se incorporan a la aplicación de entrega; no se suman a las 94 pruebas de la versión integrada. La explicación oral del ejercicio sigue pendiente. La práctica técnica guiada de navegación/Room se revalidó posteriormente, como se documenta a continuación.

El ensayo lógico del historial del mismo día está documentado [en el backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/blob/entrega/omar-eft-2026-12-14/docs/recuperacion-granjas-origen.md): 880 mediciones, 4 alertas, 3 previas intactas y 0 errores/reinserciones en un destino simulado SQLite. No certifica conciliación MySQL real. La resolución del nombre mDNS en Windows falló en el diagnóstico de las 19:17; no se declara conexión física aprobada.

### Revalidación dirigida de Room, navegación y validación visual — 16/12/2026, 19:32 Chile

En la misma copia descartable, Omar ejecutó `:app:connectedDebugAndroidTest` con sufijo de aplicación de estudio `.qa.defensa`, en el emulador EFT1612 (Android 16). La salida compartida confirma 3 pruebas finalizadas, BUILD SUCCESSFUL en 2m54s y código 0. Los casos seleccionados fueron:

- `PuntoRoomDaoInstrumentedTest`: creación, lectura y actualización de un punto, conservación de mediciones/alertas al archivar, y eliminación permitida solo sin historial, con Room en memoria.
- `MedicionUiInstrumentedTest#registroInvalidoConservaLaPantallaYPermiteVolverAlLogin`: validación del registro y navegación al login.
- `MedicionUiInstrumentedTest#campoValidadoRenderizaElMensajeDeError`: representación visible del error de campo.

Con esto la práctica técnica guiada de validación/navegación/Room queda ejecutada en emulador. La explicación individual en la defensa sigue siendo responsabilidad del estudiante. Estas 3 pruebas de repaso y las 2 nuevas unitarias del ejercicio (5 en total) no se suman a las 94 del código de entrega y no acreditan dispositivos físicos.

## Registro histórico de preparación

## Dictamen

La revisión conserva la aplicación, su arquitectura y las contribuciones originales. La ejecución final disponible acredita 21/21 pruebas unitarias Android, 26/26 instrumentadas Android y 26/26 pruebas backend, todas sin fallos, errores ni omisiones. `:app:check`, compilación Android y el gate de cobertura se informan aprobados. Lint registra 0 errores y 41 advertencias. La PWA tiene evidencia anterior de 9/9 pruebas y escenarios offline/reconexión en Chrome.

No se asigna un porcentaje final de cumplimiento ni una nota estimada: la carpeta consultada contiene ponderaciones de 13 indicadores (100 puntos), pero no la pauta oficial completa con descriptores de logro y criterios de aprobación. Varios indicadores requieren demostración individual o física. Por tanto, no existe base comprobable para declarar 100 % ni proyectar 7,0.

## Matriz de 13 indicadores

Los puntos son las ponderaciones de la matriz local `INFORME_RUBRICA.md`; el estado describe evidencia técnica y pendientes de evaluación, no puntaje obtenido.

| Indicador | Puntos | Evidencia revisada | Estado al cierre |
|---|---:|---|---|
| IE1.3.1 | 4 | Validación de formularios; pruebas unitarias y backend | Implementación y automatización respaldadas; demostrar casos inválidos |
| IE2.3.1 | 5 | Room/migraciones; 26 instrumentadas aprobadas | Automatizado aprobado; demostración offline individual pendiente |
| IE2.3.2 | 5 | Historial Git y atribución por SHA/autores | Historial disponible; publicación de evidencia y revisión Trello en curso |
| IE2.4.1 | 5 | Cámara, galería, permisos y notificaciones | Código existente; prueba física Android/iPhone pendiente |
| IE2.4.2 | 5 | Recursos nativos documentados | Modificación y explicación en vivo pendientes |
| IE3.1.1 | 5 | Compose, MVVM, StateFlow y navegación | Implementación y pruebas presentes; explicación individual pendiente |
| IE3.1.2 | 7 | API REST, OpenAPI, JWT, roles y permisos; 26 pruebas backend | Pruebas aprobadas en copia indicada; API/Docker local no accesible en este sandbox |
| IE3.1.3 | 12 | Formularios Android/PWA y validaciones | Crear un formulario nuevo en defensa pendiente |
| IE3.1.4 | 20 | Persistencia, CRUD, sincronización y evidencia PWA | Parcialmente respaldado; conciliación MySQL final y prueba cruzada pendientes |
| IE3.2.1 | 5 | Suites unitarias/integración Android y backend | Automatización aprobada; explicar fixtures/aserciones en defensa |
| IE3.2.2 | 15 | Android 26 instrumentadas; backend 26; PWA 9 anteriores | Suites documentadas; cobertura Android porcentual no disponible en esta copia |
| IE3.3.1 | 5 | APKs USB/Wi-Fi verifican firma v2; APK debug final generado | Los APK release firmados disponibles son anteriores a los últimos cambios Room; generar release final requiere configuración de firma segura |
| IE3.3.2 | 7 | Ramas, commits y tablero consultados | Evidencia Git y Trello disponible; prácticas personales no se cierran por automatización |

**Ponderación total de la tabla:** 100 puntos. **Puntaje oficial alcanzado:** no calculable con la documentación recibida.

## Resultados automatizados y cobertura

- Android unitarias: 21 aprobadas, 0 fallidas, 0 errores, 0 omitidas (XML Gradle local).
- Android instrumentadas: 26 aprobadas, 0 fallidas, 0 errores, 0 omitidas; reporte de `EFT1612(AVD) - 16`, 329,297 s.
- Android Lint: 0 errores, 41 advertencias. No se ocultaron advertencias.
- `:app:check`, compilación Android y gate de cobertura: aprobados según la salida final reportada por el equipo. La copia contiene `coverage.ec`, pero no un informe Android agregado con porcentaje; no se inventa un valor.
- Backend: 26 aprobadas, 0 fallidas, 0 errores, 0 omitidas. JaCoCo: líneas 827/908 (91,08 %), instrucciones 4.719/5.391 (87,53 %), ramas 239/428 (55,84 %), métodos 244/285 (85,61 %), complejidad 295/499 (59,12 %).
- PWA: evidencia previa 9/9; Chrome documenta viewport móvil/tablet/web, almacenamiento offline y recuperación/sincronización. No se repitió al no cambiar su código.
- Evidencia estructurada: [pruebas-resumen.json](pruebas-resumen.json).

Las copias de ejecución tienen revisiones distintas: Android parte de `8a9f311` y conserva seis archivos Room/autenticación/migración modificados localmente; backend parte de `ebb17b4`. Los reportes acreditan esas copias, no un árbol que combine automáticamente cada commit local pendiente. No se atribuye a los estudiantes una ejecución sobre un SHA diferente.

## APK y artefactos

`apksigner verify --verbose --print-certs` confirmó firma v2 válida para los APK USB y Wi-Fi guardados. `app-debug.apk` de la copia final también verifica firma v2, con certificado Android Debug. Las dos variantes USB/Wi-Fi disponibles se modificaron antes de las correcciones finales Room; por ello **no se declaran release final actualizado**. El APK firmado de release debe regenerarse usando el keystore autorizado sin copiarlo al repositorio. El build Debug final no sustituye esta entrega.

| Artefacto | Bytes | SHA-256 |
|---|---:|---|
| MedicionCloro-USB.apk | 9760656 | `1A52027C67A1BFF470A9B91D754338CBB14E977D006A8EA75757EA88171A0C97` |
| MedicionCloro-WiFi-Omar-2026-12-15.apk | 10105568 | `A9B8D188E2501A95E6C67802B1D4ABD9F099478AEE12F3EF8B4E5FD3F5564B64` |
| app-debug.apk | 17980401 | `593DE69C9F5C8640B254829BA017C0D67B33A02CE964276019DA4B073F8CA03D` |

## Backend, Docker y datos históricos

El sandbox no pudo abrir el pipe local de Docker; `http://localhost:8080/actuator/health` tampoco respondió. No se inició ni eliminó ningún contenedor. No se accedió ni escribió en bases originales. El informe anterior y los artefactos previos registran migraciones/restauración únicamente en copias aisladas; esta sesión no repitió la conciliación histórica porque el servicio local no fue accesible.

## GitHub y preservación

Se verificaron las ramas remotas `entrega/omar-eft-2026-12-14` antes de preparar los commits de documentación. En el momento de la consulta, Android apuntaba a `8a9f311adc8f24330a40a1648775f8c7e07786ac` y backend a `ebb17b4aa93d5a344c52a7822ff08ce53af32aaa`. No se modificaron `main`, `develop` ni ramas originales de Bastián. El trabajo original y autorías permanecen en sus commits; `74a07ba` y `d4e7103` son commits locales de preparación y no se reportan como publicados hasta verificar su SHA remoto.

La rama de entrega consultada es [Android](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/tree/entrega/omar-eft-2026-12-14) y [backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/omar-eft-2026-12-14). Los informes se guardan en los commits locales Android `f6c53ab68c3808d64694d3e3e8f3cb616070b1ef` y backend `6ee704d81611df976354c5f1f955ee3bd2e13874`, preparados sobre los commits locales `74a07ba` y `d4e7103`. El push queda pendiente: las ramas remotas verificadas siguen en `8a9f311` y `ebb17b4`.

## Trello

La lectura actual del tablero devuelve **54 tarjetas: 47 en Hecho y 7 en En proceso**. Este total reemplaza el conteo anterior de 49. No se cambió estado ni descripción de tarjetas. Siete pendientes reales:

1. [Ensayar explicación de firma APK y evidencias personales](https://trello.com/c/4jtQuQ2w/48-eft-ensayar-explicaci%C3%B3n-de-firma-apk-y-evidencias-personales) — requiere participación de Omar.
2. [Practicar modificación funcional y ejecutar prueba unitaria](https://trello.com/c/iGK9UDQo/47-eft-practicar-modificaci%C3%B3n-funcional-y-ejecuci%C3%B3n-de-pruebas-unitarias) — requiere ejercicio individual.
3. [Practicar validaciones, navegación y Room en vivo](https://trello.com/c/zzIj1XPp/46-eft-practicar-validaciones-navegaci%C3%B3n-y-room-en-vivo) — requiere defensa individual.
4. [Validar restauración y migraciones MySQL](https://trello.com/c/YpwYPf5R/13-eft-validar-restauraci%C3%B3n-y-migraciones-mysql) — la conciliación final MySQL no se ejecutó en esta sesión; conservar datos fuente.
5. [Repetir instrumentadas Android](https://trello.com/c/oXRvmniB/15-eft-repetir-instrumentadas-android) — evidencia final disponible, pero falta revisión/cierre humano en Trello.
6. [Comprobar sincronización Android, iPhone y tablet por Wi-Fi](https://trello.com/c/Ey1u0S3o/16-eft-comprobar-sincronizaci%C3%B3n-android-iphone-y-tablet-por-wi-fi) — requiere dispositivos físicos.
7. [Revisar en conjunto cambios y preparar defensa](https://trello.com/c/uAZCERLV/17-eft-revisar-en-conjunto-cambios-y-preparar-defensa) — requiere ambos integrantes.

## Guía de defensa y pendientes humanos

Usar `EJERCICIOS_EN_VIVO.md` y `GUIA_ESTUDIO.md` del repositorio Android como guion:

1. En una copia aislada, cambiar una regla de validación por campo y añadir un caso unitario; ejecutar `.\gradlew.bat :app:testDebugUnitTest --tests '*ValidacionUsuarioTest'`.
2. Explicar el flujo Compose → ViewModel → `StateFlow` → Repository/DAO, mostrar navegación y persistencia Room offline.
3. Crear un formulario con estado UI, campos obligatorios, errores visibles y persistencia; no editar código en vivo de Bastián durante el ejercicio.
4. Explicar Retrofit/API, DTO, JWT, rol/permisos, separación por empresa/granja y prueba de integración backend; explicar por qué el backend es monolito modular.
5. Mostrar `apksigner verify --verbose --print-certs <APK>` y distinguir debug firmado de release firmado con clave autorizada.
6. Omar y Bastián deben practicar sus cambios individualmente; ensayar juntos roles, contribuciones Git y prueba unitaria.

Pruebas que requieren intervención/equipo humano: instalar y recorrer el APK en dispositivo físico; cámara/galería y GPS reales; sincronización Android–iPhone–tablet en el mismo Wi-Fi; validar URL HTTPS y API en Docker activo; ensayo individual y conjunto; regenerar release con el keystore protegido. No se declaran aprobadas por simulación.

## Archivos/commits del cierre

- Informe: `INFORME_FINAL_EFT.md`.
- Evidencia agregada: `docs/eft/cierre-20261216/pruebas-resumen.json`.
- Matriz y reporte de prueba: este documento.
- Android, informe y evidencia: commit local `f6c53ab68c3808d64694d3e3e8f3cb616070b1ef`; el informe de estado está en `707d7c0` y el resumen filtrado en `9f22385`. Push pendiente.
- Backend, informe y JaCoCo: commit local `6ee704d81611df976354c5f1f955ee3bd2e13874`; corrección de formato posterior `6a46445`. Push pendiente.
- Trello: solo lectura; las 7 tarjetas anteriores siguen abiertas.
