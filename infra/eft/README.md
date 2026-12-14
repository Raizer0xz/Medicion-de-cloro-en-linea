# Preparación del despliegue de evaluación

El despliegue requiere autorización de Omar para crear recursos en su suscripción y para copiar la base de datos elegida. La propuesta es una VM Linux en [Azure for Students](https://azure.microsoft.com/en-us/free/students/) con crédito disponible y su [límite de gasto](https://learn.microsoft.com/en-us/azure/cost-management-billing/manage/spending-limit) activo. Usar una [IP pública estática](https://learn.microsoft.com/en-us/azure/virtual-network/ip-services/public-ip-addresses) y un nombre DNS estable. Verificar cuotas, capacidad y consumo estimado en la suscripción antes de asignar recursos.

Caddy sirve la PWA y enruta las solicitudes REST al mismo origen. Gestiona [HTTPS y la renovación del certificado](https://caddyserver.com/docs/automatic-https). MariaDB guarda datos en un volumen persistente de la VM. Su puerto y el de Spring Boot quedan dentro de las redes de Compose. Los dispositivos usan la misma URL pública y no necesitan tener encendidos los computadores del equipo.

## Artefactos y configuración

1. Empaquetar la API desde [`feat/omar-correcciones-eft`](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/feat/omar-correcciones-eft) con `mvnw.cmd -B verify`. Copiar el JAR ejecutable como `runtime/cloro.jar`.
2. Desde `pwa/`, usar `npm ci`. Compilar con `VITE_API_BASE_URL=https://<dominio>` y `npm run build`. Copiar el contenido de `dist/` a `runtime/pwa/`. Guardar los hashes de ambos artefactos y los commits de origen.
3. Copiar `env.example` a `.env` en la VM, limitar sus permisos a `0600` y completar el dominio y tres secretos independientes. Generar claves aleatorias de al menos 32 bytes y mantener el secreto JWT estable entre reinicios. Restringir el acceso a Docker a los operadores autorizados de la VM.
4. Abrir 80 y 443 a Internet y gestionar SSH con clave y un origen administrativo restringido. Validar la configuración con `docker compose config --quiet`.

## Recuperar los datos sin intervenir el origen

Antes del cambio, sincronizar las mediciones pendientes de los clientes contra su API actual. Tomar una copia consistente de la base autorizada, cifrarla y registrar los conteos de usuarios, roles, asignaciones, granjas, puntos, mediciones y alertas. Los historiales guardados solo en el dispositivo se conservan allí hasta que su sincronización esté confirmada.

En una instancia de restauración dedicada, iniciar `docker compose up -d db`. Restaurar el respaldo en `cloro_eft` con acceso administrativo local a la VM. Revisar qué migraciones ya están aplicadas y ejecutar sobre la copia únicamente las pendientes de [`db/migration`](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/feat/omar-correcciones-eft/src/main/resources/db/migration), en orden de versión. Mantener la base de origen y el respaldo intactos. En una base de evaluación vacía, la creación inicial del esquema mediante JPA puede hacerse una vez con `EFT_SCHEMA_ACTION=update`. Volver a `validate` antes de publicar.

Comprobar conteos y relaciones en la copia. Validar acceso con cuentas autorizadas de distintos roles y granjas, y confirmar que conserva su historial. Mantener Spring en el perfil por defecto para evitar la carga de datos de demostración. Iniciar los servicios con `docker compose up -d` después de la validación.

## Pruebas de aceptación y APK

- Verificar que `https://<dominio>/` sirve la PWA y que `https://<dominio>/actuator/health` informa `UP` con un certificado público válido.
- Configurar `RELEASE_API_BASE_URL=https://<dominio>/` y compilar el release Android con una clave autorizada. Para actualizar una instalación, usar el mismo identificador y certificado de firma. Verificar con `apksigner verify --verbose --print-certs` y registrar su SHA-256.
- Apagar los computadores locales y ejecutar la prueba en dispositivos físicos. Cubrir Wi-Fi doméstico, Wi-Fi de Duoc UC, 4G y 5G, con fecha, modelo, sistema y resultado por red.
- Crear una medición ficticia en Android y confirmar que aparece en iPhone y tablet. Registrar otra desde la PWA y comprobarla en Android. Verificar roles, acceso a granjas, filtro de fecha, historial, alertas y la persistencia después de reiniciar la API.

El calendario disponible filtra mediciones por fecha. La agenda de tareas no existe como entidad persistida. Los resultados físicos y la firma apuntando a la URL definitiva quedan abiertos hasta el despliegue autorizado.
