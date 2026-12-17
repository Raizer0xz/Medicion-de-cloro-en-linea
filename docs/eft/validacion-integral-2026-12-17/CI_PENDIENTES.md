# Pruebas pendientes en GitHub Actions

La rama `qa/pruebas-pendientes-2026-12-17` prepara una ejecución aislada con un runner Ubuntu hospedado. El flujo se inicia al publicar cambios en esa rama. Requiere que GitHub Actions esté habilitado para el repositorio.

## Android

El trabajo Android instala el SDK, inicia un emulador con KVM y ejecuta `:app:check`, `:app:connectedDebugAndroidTest` y los informes JaCoCo. Los informes se guardan como artefacto de la ejecución. Si el emulador no arranca o una prueba falla, el trabajo queda fallido.

## Docker y navegador

El trabajo Docker obtiene el backend fijado en `0db3229`, ejecuta Maven y compila la PWA. Levanta Compose con MySQL, API y Caddy en un proyecto temporal, con credenciales aleatorias y cuentas ficticias. Ejecuta el navegador sobre HTTPS local y elimina los volúmenes exclusivos de ese proyecto al terminar.

El perfil `dev,examen` se limita a este ensayo. El certificado interno de Caddy se acepta únicamente para la conexión local de prueba. El script `infra/eft/ci/validar-compose.sh` exige un identificador de ejecución de GitHub Actions.

## Alcance

La configuración de Compose se validó localmente con Docker Compose 2.26.1. La ejecución completa requiere un runner con Docker y KVM. Consultar el resultado real en la pestaña Actions antes de considerar aprobada la prueba.

Las pruebas de dispositivos físicos, la firma de la APK final y la defensa individual requieren evidencia en el equipo de entrega. No se utilizan datos reales ni claves de firma en el flujo.
