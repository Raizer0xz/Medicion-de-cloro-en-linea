# Verificación Android — cierre 16-12-2026

## Resultado

- `:app:testDebugUnitTest`: 21 aprobadas, 0 fallidas, 0 omitidas.
- `:app:connectedDebugAndroidTest`: 26 aprobadas, 0 fallidas, 0 omitidas. Evidencia XML final: `instrumentadas-finales/TEST-EFT1612(AVD) - 16-_app-.xml` (26; 329,297 s).
- `:app:check`: aprobado en la ejecución final comunicada por el equipo.
- Build Android: aprobado en la ejecución final comunicada por el equipo.
- Lint: 0 errores, 41 advertencias.
- Gate de cobertura: aprobado según la ejecución final. `coverage.ec` se conservó; en el directorio de prueba entregado no existe el informe Android JaCoCo agregado con porcentaje, así que el porcentaje global Android queda sin acreditar.

## Fuente exacta de los resultados

La copia Android usada para las pruebas parte de `8a9f311` y tiene seis archivos Room/autenticación/migración modificados localmente al ejecutar. No estaba en una rama y esas diferencias no tienen commit en la copia indicada. El artefacto APK debug se generó después de esos cambios. Los APK release USB y Wi-Fi disponibles verifican firma v2, pero su fecha/hash preceden los cambios Room; no se presentan como release final actualizado.

## Comprobación de firma

`apksigner verify --verbose --print-certs` aprobó los APK USB y Wi-Fi disponibles (firma v2, 1 firmante). El debug final verifica firma v2 con certificado Android Debug. No se publicó keystore, contraseña ni clave.

| Artefacto | SHA-256 |
|---|---|
| USB firmado (snapshot anterior) | `1A52027C67A1BFF470A9B91D754338CBB14E977D006A8EA75757EA88171A0C97` |
| Wi-Fi firmado (snapshot anterior) | `A9B8D188E2501A95E6C67802B1D4ABD9F099478AEE12F3EF8B4E5FD3F5564B64` |
| Debug generado en la copia de pruebas | `593DE69C9F5C8640B254829BA017C0D67B33A02CE964276019DA4B073F8CA03D` |

La variante Release final firmada no se pudo producir/verificar en esta sesión: la configuración de firma segura no está presente en los archivos de propiedades accesibles del proyecto. Generarla requiere que Omar use la clave autorizada localmente.
