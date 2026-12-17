# Cobertura adicional de Android

La [ejecución 7](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/actions/runs/50028967631) aprobó los trabajos Android y Docker sobre el commit `2dfcb385d9b2b4c018805e5fb6515c4b84098a5f`. El código de producción Android no cambió respecto de la ejecución 5.

| Comprobación | Resultado |
| --- | --- |
| Unitarias Android | 44/44 aprobadas |
| Instrumentadas Android | 33/33 aprobadas, sin omisiones |
| JaCoCo global combinado | 2823/5066 líneas (55,72 %) y 802/2083 ramas (38,50 %) |
| Reglas de dominio | 93/96 líneas (96,88 %) y 124/166 ramas (74,70 %) |
| Docker | Aprobado |

Las cinco pruebas nuevas cubren asociaciones de sincronización, claves idempotentes, entradas inválidas del índice y eventos de navegación. El ZIP de informes tiene SHA-256 `3d9a2f6d49c82e045aac8e66c3d6e87e7137608b2c88a57c81bec2c24da29e53`. El artefacto de GitHub vence el 24 de diciembre de 2026.

## Backend

El flujo Docker de la ejecución 7 utilizó el backend `7f1cf0651e57a3ea8e86e8b634b418fb97fa9ca4`. Posteriormente se añadieron únicamente pruebas del backend. La [versión compartida del backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/d692e0ffef1ed95cd38ab50cb3b269718eb37e03) aprobó localmente 57/57 con 95,08 % de líneas y 69,42 % de ramas.

## Pendientes

La cobertura global aún no llega al 100 %. Quedan la firma de una APK de entrega actualizada y las comprobaciones físicas indicadas en [revisiones](QA_REVISIONES.md).
