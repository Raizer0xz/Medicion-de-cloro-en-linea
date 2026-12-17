> **Actualización del 17/12/2026** — La [ejecución 7](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/actions/runs/50028967631) aprobó Android y Docker. Se verificaron 44 pruebas unitarias y 33 instrumentadas. La cobertura Android combinada llegó a 55,72 % de líneas y 38,50 % de ramas. El backend ampliado aprobó 57/57 pruebas con 95,08 % de líneas y 69,42 % de ramas. Véase [cobertura adicional](QA_COBERTURA_ADICIONAL.md).

# Validación integral de Omar Piña y Bastián Flores

## Versión comprobada

La base de esta entrega QA es el commit `f8c155043696e644b5dc07f6e79300e211f92b78` del repositorio Android/PWA. El flujo usa el backend `cc726f60ed0548f7fdb2dabdc28f3ab0140bd3c7`. La [ejecución 5](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/actions/runs/49995321813) terminó correctamente en Android y Docker. Este documento se añade sobre ese código.

- [Backend compartido](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/qa/validacion-integral-2026-12-17)
- [Rama compartida Android y PWA](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/tree/qa/validacion-integral-2026-12-17)

## Resultados

| Comprobación | Resultado |
| --- | --- |
| Android, pruebas unitarias | 44 de 44 aprobadas |
| Android, pruebas instrumentadas en emulador | 28 de 28 aprobadas |
| Android, Lint | 0 errores y 42 advertencias |
| Android, cobertura combinada JaCoCo | 2787 de 5066 líneas (55,01 %) y 788 de 2083 ramas (37,83 %) |
| Dominio Android | 93 de 96 líneas (96,88 %) y 124 de 166 ramas (74,70 %) |
| Backend, pruebas Maven | 31 de 31 aprobadas |
| Backend, cobertura JaCoCo | 897 de 976 líneas (91,91 %) y 294 de 484 ramas (60,74 %) |
| PWA | Compilación correcta y 13 pruebas aprobadas |
| Docker y navegador | Aprobados con HTTPS, MySQL y los cuatro roles. Se verificaron la cola sin conexión y la consulta de cambios después de editar. |

Los informes Android están en los artefactos de la ejecución 5, disponibles hasta el 24 de diciembre de 2026. El archivo descargado `informes-android-ci.zip` tuvo SHA-256 `f35fac1ba8414ad4ef22f52f107c01730f87c3c3459eb9646b52f1e4981ef2b3`. Conviene conservar una copia antes de su vencimiento.

## Base de datos y revisiones

MySQL 8.4.13 es el motor principal de la entrega. La migración V9 se aplicó dos veces tanto en MySQL como en MariaDB 11.8.9, conservando un registro de prueba. También se verificó la consulta de revisiones por API con MariaDB. Estas verificaciones cubren los casos ejecutados y no acreditan equivalencia completa entre motores.

La edición y eliminación registran usuario, fecha UTC y valores anteriores y posteriores. El backend valida el acceso por granja y protege los puntos con historial. La PWA permite consultar los cambios desde el historial.

## Pruebas adicionales y límites

Se creó una prueba adicional de navegación en un commit posterior de la rama de pruebas. La [ejecución 6](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/actions/runs/49996807962) aún no aportaba un resultado Android verificable al cerrar este informe. Esta prueba queda fuera de las cifras anteriores y de la versión compartida aquí.

Las APK firmadas anteriores se conservan. Una APK de esta versión requiere generar y verificar una nueva firma con la clave de entrega correspondiente. Quedan por comprobar en dispositivos físicos la sincronización entre equipos y la recepción real de correo y WhatsApp. También corresponde preparar la demostración y defensa individual según la rúbrica.

La cobertura global aún tiene líneas y ramas sin ejecutar. La nota depende de la rúbrica y la defensa.
