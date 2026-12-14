# Preparación de la integración

| Fuente | Avances que se incorporarán |
| --- | --- |
| Android y PWA, `feat/omar-ios-pwa` | PWA adaptable, gestión por empresa y granja, filtros de calendario, interfaz Android y material de defensa. |
| Android de evaluación, `feat/cobertura-eft` | Retrofit y catálogos de la API, cuenta y perfil, recuperación de clave, caché Room por usuario y punto, pruebas de repositorios y variante USB firmada. |
| Android, aportes previos de Bastián en `a525085` y sus ancestros | Cola local, sincronización, historial remoto, conservación de ediciones, sesiones y flujos de alertas. |
| Backend, `feat/omar-correcciones-eft` | Contrato REST, validación, idempotencia, control de roles/empresas, migraciones y pruebas de integración. |

El ancestro común de las dos ramas Android es `4515972`. La simulación de merge detectó ediciones concurrentes en Gradle, manifiestos, DTO de Retrofit, repositorios de puntos y mediciones, navegación, formularios y ViewModels. La rama USB y la rama de Omar mantienen flujos locales diferentes. Conservar ambas requiere reconciliar el modelo de datos y la navegación antes de unir las pantallas.

1. Crear una rama de integración a partir de la versión USB, que incorpora las pruebas de repositorios y el mecanismo de firma para la evaluación. Preservar los commits originales de ambos integrantes.
2. Incorporar la PWA y la documentación de Omar. En Android, portar la interfaz y los flujos por módulo, conservando primero las rutas de Retrofit, el esquema Room y los cambios de Bastián que preservan modificaciones locales sin sincronizar.
3. Contrastar Retrofit y PWA con la misma versión de la API. Validar permisos por rol y granja, registro y reintento de una medición, actualización del historial, acciones correctivas y cierre de alerta. Usar MariaDB QA con respaldo y datos ficticios para verificar las migraciones.
4. Probar actualización sobre una base Android previa y una instalación limpia. Ejecutar pruebas unitarias, instrumentadas, lint y las verificaciones de cobertura de ambos clientes/backend. Verificar el APK con la firma de evaluación. Repetir el flujo en Safari/iPhone y Android con la misma base QA.
5. Revisar la rama de integración con Bastián y obtener autorización explícita antes de un merge a `main` o `develop`.
