# INFORME FINAL EFT â€” DSY1105

**Proyecto:** MediciÃ³n de Cloro en LÃ­nea
**Equipo:** Omar PiÃ±a y BastiÃ¡n Flores
**Corte:** 16-12-2026 (America/Santiago)
**Estado:** cierre tÃ©cnico con evidencia automatizada; evaluaciÃ³n individual y ensayos fÃ­sicos pendientes.

## Dictamen

La revisiÃ³n conserva la aplicaciÃ³n, su arquitectura y las contribuciones originales. La ejecuciÃ³n final disponible acredita 21/21 pruebas unitarias Android, 26/26 instrumentadas Android y 26/26 pruebas backend, todas sin fallos, errores ni omisiones. `:app:check`, compilaciÃ³n Android y el gate de cobertura se informan aprobados. Lint registra 0 errores y 41 advertencias. La PWA tiene evidencia anterior de 9/9 pruebas y escenarios offline/reconexiÃ³n en Chrome.

No se asigna un porcentaje final de cumplimiento ni una nota estimada: la carpeta consultada contiene ponderaciones de 13 indicadores (100 puntos), pero no la pauta oficial completa con descriptores de logro y criterios de aprobaciÃ³n. Varios indicadores requieren demostraciÃ³n individual o fÃ­sica. Por tanto, no existe base comprobable para declarar 100 % ni proyectar 7,0.

## Matriz de 13 indicadores

Los puntos son las ponderaciones de la matriz local `INFORME_RUBRICA.md`; el estado describe evidencia tÃ©cnica y pendientes de evaluaciÃ³n, no puntaje obtenido.

| Indicador | Puntos | Evidencia revisada | Estado al cierre |
|---|---:|---|---|
| IE1.3.1 | 4 | ValidaciÃ³n de formularios; pruebas unitarias y backend | ImplementaciÃ³n y automatizaciÃ³n respaldadas; demostrar casos invÃ¡lidos |
| IE2.3.1 | 5 | Room/migraciones; 26 instrumentadas aprobadas | Automatizado aprobado; demostraciÃ³n offline individual pendiente |
| IE2.3.2 | 5 | Historial Git y atribuciÃ³n por SHA/autores | Historial disponible; publicaciÃ³n de evidencia y revisiÃ³n Trello en curso |
| IE2.4.1 | 5 | CÃ¡mara, galerÃ­a, permisos y notificaciones | CÃ³digo existente; prueba fÃ­sica Android/iPhone pendiente |
| IE2.4.2 | 5 | Recursos nativos documentados | ModificaciÃ³n y explicaciÃ³n en vivo pendientes |
| IE3.1.1 | 5 | Compose, MVVM, StateFlow y navegaciÃ³n | ImplementaciÃ³n y pruebas presentes; explicaciÃ³n individual pendiente |
| IE3.1.2 | 7 | API REST, OpenAPI, JWT, roles y permisos; 26 pruebas backend | Pruebas aprobadas en copia indicada; API/Docker local no accesible en este sandbox |
| IE3.1.3 | 12 | Formularios Android/PWA y validaciones | Crear un formulario nuevo en defensa pendiente |
| IE3.1.4 | 20 | Persistencia, CRUD, sincronizaciÃ³n y evidencia PWA | Parcialmente respaldado; conciliaciÃ³n MySQL final y prueba cruzada pendientes |
| IE3.2.1 | 5 | Suites unitarias/integraciÃ³n Android y backend | AutomatizaciÃ³n aprobada; explicar fixtures/aserciones en defensa |
| IE3.2.2 | 15 | Android 26 instrumentadas; backend 26; PWA 9 anteriores | Suites documentadas; cobertura Android porcentual no disponible en esta copia |
| IE3.3.1 | 5 | APKs USB/Wi-Fi verifican firma v2; APK debug final generado | Los APK release firmados disponibles son anteriores a los Ãºltimos cambios Room; generar release final requiere configuraciÃ³n de firma segura |
| IE3.3.2 | 7 | Ramas, commits y tablero consultados | Evidencia Git y Trello disponible; prÃ¡cticas personales no se cierran por automatizaciÃ³n |

**PonderaciÃ³n total de la tabla:** 100 puntos. **Puntaje oficial alcanzado:** no calculable con la documentaciÃ³n recibida.

## Resultados automatizados y cobertura

- Android unitarias: 21 aprobadas, 0 fallidas, 0 errores, 0 omitidas (XML Gradle local).
- Android instrumentadas: 26 aprobadas, 0 fallidas, 0 errores, 0 omitidas; reporte de `EFT1612(AVD) - 16`, 329,297 s.
- Android Lint: 0 errores, 41 advertencias. No se ocultaron advertencias.
- `:app:check`, compilaciÃ³n Android y gate de cobertura: aprobados segÃºn la salida final reportada por el equipo. La copia contiene `coverage.ec`, pero no un informe Android agregado con porcentaje; no se inventa un valor.
- Backend: 26 aprobadas, 0 fallidas, 0 errores, 0 omitidas. JaCoCo: lÃ­neas 827/908 (91,08 %), instrucciones 4.719/5.391 (87,53 %), ramas 239/428 (55,84 %), mÃ©todos 244/285 (85,61 %), complejidad 295/499 (59,12 %).
- PWA: evidencia previa 9/9; Chrome documenta viewport mÃ³vil/tablet/web, almacenamiento offline y recuperaciÃ³n/sincronizaciÃ³n. No se repitiÃ³ al no cambiar su cÃ³digo.
- Evidencia estructurada: [pruebas-resumen-publicable.json](pruebas-resumen-publicable.json).

Las copias de ejecuciÃ³n tienen revisiones distintas: Android parte de `8a9f311` y conserva seis archivos Room/autenticaciÃ³n/migraciÃ³n modificados localmente; backend parte de `ebb17b4`. Los reportes acreditan esas copias, no un Ã¡rbol que combine automÃ¡ticamente cada commit local pendiente. No se atribuye a los estudiantes una ejecuciÃ³n sobre un SHA diferente.

## APK y artefactos

`apksigner verify --verbose --print-certs` confirmÃ³ firma v2 vÃ¡lida para los APK USB y Wi-Fi guardados. `app-debug.apk` de la copia final tambiÃ©n verifica firma v2, con certificado Android Debug. Las dos variantes USB/Wi-Fi disponibles se modificaron antes de las correcciones finales Room; por ello **no se declaran release final actualizado**. El APK firmado de release debe regenerarse usando el keystore autorizado sin copiarlo al repositorio. El build Debug final no sustituye esta entrega.

| Artefacto | Bytes | SHA-256 |
|---|---:|---|
| MedicionCloro-USB.apk | 9760656 | `1A52027C67A1BFF470A9B91D754338CBB14E977D006A8EA75757EA88171A0C97` |
| MedicionCloro-WiFi-Omar-2026-12-15.apk | 10105568 | `A9B8D188E2501A95E6C67802B1D4ABD9F099478AEE12F3EF8B4E5FD3F5564B64` |
| app-debug.apk | 17980401 | `593DE69C9F5C8640B254829BA017C0D67B33A02CE964276019DA4B073F8CA03D` |

## Backend, Docker y datos histÃ³ricos

El sandbox no pudo abrir el pipe local de Docker; `http://localhost:8080/actuator/health` tampoco respondiÃ³. No se iniciÃ³ ni eliminÃ³ ningÃºn contenedor. No se accediÃ³ ni escribiÃ³ en bases originales. El informe anterior y los artefactos previos registran migraciones/restauraciÃ³n Ãºnicamente en copias aisladas; esta sesiÃ³n no repitiÃ³ la conciliaciÃ³n histÃ³rica porque el servicio local no fue accesible.

## GitHub y preservaciÃ³n

Se verificaron las ramas remotas `entrega/omar-eft-2026-12-14` antes de preparar los commits de documentaciÃ³n. En el momento de la consulta, Android apuntaba a `8a9f311adc8f24330a40a1648775f8c7e07786ac` y backend a `ebb17b4aa93d5a344c52a7822ff08ce53af32aaa`. No se modificaron `main`, `develop` ni ramas originales de BastiÃ¡n. El trabajo original y autorÃ­as permanecen en sus commits; `74a07ba` y `d4e7103` son commits locales de preparaciÃ³n y no se reportan como publicados hasta verificar su SHA remoto.

La rama de entrega consultada es [Android](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/tree/entrega/omar-eft-2026-12-14) y [backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/omar-eft-2026-12-14). Los commits nuevos de documentaciÃ³n y sus hashes se registran al final de este documento una vez publicados.

## Trello

La lectura actual del tablero devuelve **54 tarjetas: 47 en Hecho y 7 en En proceso**. Este total reemplaza el conteo anterior de 49. No se cambiÃ³ estado ni descripciÃ³n de tarjetas. Siete pendientes reales:

1. [Ensayar explicaciÃ³n de firma APK y evidencias personales](https://trello.com/c/4jtQuQ2w/48-eft-ensayar-explicaci%C3%B3n-de-firma-apk-y-evidencias-personales) â€” requiere participaciÃ³n de Omar.
2. [Practicar modificaciÃ³n funcional y ejecutar prueba unitaria](https://trello.com/c/iGK9UDQo/47-eft-practicar-modificaci%C3%B3n-funcional-y-ejecuci%C3%B3n-de-pruebas-unitarias) â€” requiere ejercicio individual.
3. [Practicar validaciones, navegaciÃ³n y Room en vivo](https://trello.com/c/zzIj1XPp/46-eft-practicar-validaciones-navegaci%C3%B3n-y-room-en-vivo) â€” requiere defensa individual.
4. [Validar restauraciÃ³n y migraciones MySQL](https://trello.com/c/YpwYPf5R/13-eft-validar-restauraci%C3%B3n-y-migraciones-mysql) â€” la conciliaciÃ³n final MySQL no se ejecutÃ³ en esta sesiÃ³n; conservar datos fuente.
5. [Repetir instrumentadas Android](https://trello.com/c/oXRvmniB/15-eft-repetir-instrumentadas-android) â€” evidencia final disponible, pero falta revisiÃ³n/cierre humano en Trello.
6. [Comprobar sincronizaciÃ³n Android, iPhone y tablet por Wi-Fi](https://trello.com/c/Ey1u0S3o/16-eft-comprobar-sincronizaci%C3%B3n-android-iphone-y-tablet-por-wi-fi) â€” requiere dispositivos fÃ­sicos.
7. [Revisar en conjunto cambios y preparar defensa](https://trello.com/c/uAZCERLV/17-eft-revisar-en-conjunto-cambios-y-preparar-defensa) â€” requiere ambos integrantes.

## GuÃ­a de defensa y pendientes humanos

Usar `EJERCICIOS_EN_VIVO.md` y `GUIA_ESTUDIO.md` del repositorio Android como guion:

1. En una copia aislada, cambiar una regla de validaciÃ³n por campo y aÃ±adir un caso unitario; ejecutar `.\gradlew.bat :app:testDebugUnitTest --tests '*ValidacionUsuarioTest'`.
2. Explicar el flujo Compose â†’ ViewModel â†’ `StateFlow` â†’ Repository/DAO, mostrar navegaciÃ³n y persistencia Room offline.
3. Crear un formulario con estado UI, campos obligatorios, errores visibles y persistencia; no editar cÃ³digo en vivo de BastiÃ¡n durante el ejercicio.
4. Explicar Retrofit/API, DTO, JWT, rol/permisos, separaciÃ³n por empresa/granja y prueba de integraciÃ³n backend; explicar por quÃ© el backend es monolito modular.
5. Mostrar `apksigner verify --verbose --print-certs <APK>` y distinguir debug firmado de release firmado con clave autorizada.
6. Omar y BastiÃ¡n deben practicar sus cambios individualmente; ensayar juntos roles, contribuciones Git y prueba unitaria.

Pruebas que requieren intervenciÃ³n/equipo humano: instalar y recorrer el APK en dispositivo fÃ­sico; cÃ¡mara/galerÃ­a y GPS reales; sincronizaciÃ³n Androidâ€“iPhoneâ€“tablet en el mismo Wi-Fi; validar URL HTTPS y API en Docker activo; ensayo individual y conjunto; regenerar release con el keystore protegido. No se declaran aprobadas por simulaciÃ³n.

## Archivos/commits del cierre

- Informe: `INFORME_FINAL_EFT.md`.
- Evidencia agregada: `docs/eft/cierre-20261216/pruebas-resumen.json`.
- Matriz y reporte de prueba: este documento.
- DocumentaciÃ³n y resumen de evidencias Android: se publican en un commit nuevo de la rama de entrega; SHA enlazado en el cierre entregado.
- Backend, commit local de documentación/cobertura: `6ee704d81611df976354c5f1f955ee3bd2e13874` (autor OpenAI Codex), sobre `d4e7103`. Aún no publicado; la rama remota continúa en `ebb17b4`.
- Trello: solo lectura; las 7 tarjetas anteriores siguen abiertas.
