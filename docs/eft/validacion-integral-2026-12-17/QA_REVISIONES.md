# Revisiones y pruebas pendientes

Proyecto de Omar Piña y Bastián Flores. Backend de pruebas fijado en `cc726f60ed0548f7fdb2dabdc28f3ab0140bd3c7`.

## Verificación local

- El backend aprobó 31/31 pruebas con 91,91 % de líneas y 60,74 % de ramas en JaCoCo.
- La edición y eliminación guardan revisiones con fecha UTC, usuario y valores. Se comprueban los permisos por granja y se preservan los puntos con historial.
- La migración V9 se ejecutó dos veces en MySQL 8.4.13 y MariaDB 11.8.9 con un registro sintético conservado. En MariaDB también se verificó la consulta de revisiones por API.
- La PWA compiló y aprobó 13 pruebas. Chromium con HTTPS y MySQL verificó los cuatro roles, la cola sin conexión y la consulta de cambios después de editar.
- El historial de cambios se puede consultar desde «Ver cambios» en el historial de la PWA.

## Android y Docker

En la [ejecución 4](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/actions/runs/49993728024), Docker y el navegador aprobaron. Android ejecutó 28 pruebas instrumentadas y una falló en la pantalla mediana. Se ajustó la cantidad de columnas al ancho disponible. La siguiente ejecución verifica la corrección junto al backend actualizado.

## Pendientes físicos

La prueba de sincronización entre teléfonos, la recepción real de correo o WhatsApp y la firma de una APK nueva requieren el equipo y las credenciales de entrega. Las APK firmadas anteriormente se conservan. La evidencia de una firma anterior no cubre cambios posteriores.

La nota final depende de la rúbrica y de la defensa individual.
