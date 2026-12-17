# Preparación del despliegue de evaluación

El despliegue requiere autorización de Omar para crear recursos en su suscripción y para copiar la base de datos elegida. La propuesta es una VM Linux en [Azure for Students](https://azure.microsoft.com/en-us/free/students/) con crédito disponible y su [límite de gasto](https://learn.microsoft.com/en-us/azure/cost-management-billing/manage/spending-limit) activo. Usar una [IP pública estática](https://learn.microsoft.com/en-us/azure/virtual-network/ip-services/public-ip-addresses) y un nombre DNS estable. Verificar cuotas, capacidad y consumo estimado en la suscripción antes de asignar recursos.

Caddy sirve la PWA y enruta las solicitudes REST al mismo origen. Gestiona [HTTPS y la renovación del certificado](https://caddyserver.com/docs/automatic-https). Una instancia MySQL 8.4 guarda los datos en el volumen persistente `mysql-data`. Su puerto y el de Spring Boot quedan en las redes privadas de Compose. Ambos integrantes y sus dispositivos usan la misma URL pública, el mismo backend y la misma base MySQL.

## Piloto en Azure para Estudiantes

La [plantilla Bicep](azure.bicep) prepara una VM Ubuntu 24.04 de 4 GiB en el
grupo de recursos de evaluación, un disco Standard SSD de 32 GiB y una IP
estática con DNS de Azure. El archivo [cloud-init](cloud-init.yaml) prepara
Docker y `/opt/cloro-eft`. Los accesos públicos son HTTP y HTTPS. SSH usa
una clave y admite solo la IPv4 de administración indicada en la plantilla.

Chile Central es la primera opción, sujeta a capacidad y cuota. Azure para
Estudiantes ofrece crédito que cubre el consumo elegible mientras el límite
de gasto esté activo. Antes de crear recursos, comprobar tipo de suscripción,
saldo, vigencia y precio del conjunto VM, disco, IP y tráfico. Mantener la
suscripción estudiantil. Excluir Marketplace, licencias de pago y cambios a
pago por uso. [Azure para Estudiantes](https://azure.microsoft.com/en-us/free/students/) ·
[Límite de gasto](https://learn.microsoft.com/en-us/azure/cost-management-billing/manage/spending-limit)

Tras la autorización, validar la plantilla con el grupo de evaluación y
revisar el resultado de `az deployment group what-if`. Aplicar únicamente a
ese grupo. Tomar la URL del resultado `httpsUrl` y comprobar su DNS antes
de iniciar Caddy. Preparar un respaldo lógico privado del piloto antes de
retirar recursos. Una VM desasignada puede conservar el disco y la IP con
consumo asociado. Registrar cuándo termina el piloto y revisar dicho consumo.

## Artefactos y configuración

1. Empaquetar la API desde la [rama de entrega de Omar](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/tree/entrega/omar-eft-2026-12-14) con `mvnw.cmd -B verify`. Copiar el JAR ejecutable como `runtime/cloro.jar`.
2. Desde `pwa/`, usar `npm ci`. Compilar con `VITE_API_BASE_URL=https://<dominio>` y `npm run build`. Copiar el contenido de `dist/` a `runtime/pwa/`. Guardar los hashes de ambos artefactos y los commits de origen.
3. Copiar `env.example` a `.env` en la VM, limitar sus permisos a `0600` y completar el dominio y tres secretos independientes. Generar claves aleatorias de al menos 32 bytes y mantener el secreto JWT estable entre reinicios. Restringir el acceso a Docker a los operadores autorizados de la VM.
4. Abrir 80 y 443 a Internet y gestionar SSH con clave y un origen administrativo restringido. Validar la configuración con `docker compose config --quiet`.

## Recuperar los datos sin intervenir el origen

Antes del cambio, sincronizar las mediciones pendientes de los clientes contra su API actual. Tomar una copia consistente de la base autorizada, cifrarla y registrar los conteos de usuarios, roles, asignaciones, granjas, puntos, mediciones y alertas. Los historiales guardados solo en el dispositivo se conservan allí hasta que su sincronización esté confirmada.

En una instancia MySQL dedicada, iniciar `docker compose up -d db`. El primer
despliegue solo usa datos ficticios. Para una restauración autorizada, importa
un respaldo lógico en `cloro_eft`, revisa las migraciones aplicadas y ejecuta
las pendientes de V1 a V6 sobre la copia. El volumen `mysql-data` se crea
aparte de cualquier volumen anterior de MariaDB. Para inicializar el esquema
de una base vacía mediante JPA, usa `EFT_SCHEMA_ACTION=update` una vez y
vuelve a `validate` antes de publicar.

Comprobar conteos y relaciones en la copia. Validar acceso con cuentas autorizadas de distintos roles y granjas, y confirmar que conserva su historial. Mantener Spring en el perfil por defecto para evitar la carga de datos de demostración. Iniciar los servicios con `docker compose up -d` después de la validación.

## Pruebas de aceptación y APK

- Verificar que `https://<dominio>/` sirve la PWA y que `https://<dominio>/actuator/health` informa `UP` con un certificado público válido.
- Configurar `RELEASE_API_BASE_URL=https://<dominio>/` y compilar el release Android con una clave autorizada. Para actualizar una instalación, usar el mismo identificador y certificado de firma. Verificar con `apksigner verify --verbose --print-certs` y registrar su SHA-256.
- Apagar los computadores locales y ejecutar la prueba en dispositivos físicos. Cubrir Wi-Fi doméstico, Wi-Fi de Duoc UC, 4G y 5G, con fecha, modelo, sistema y resultado por red.
- Crear una medición ficticia en Android y confirmar que aparece en iPhone y tablet. Registrar otra desde la PWA y comprobarla en Android. Verificar roles, acceso a granjas, filtro de fecha, historial, alertas y la persistencia después de reiniciar la API.

El calendario disponible filtra mediciones por fecha. La agenda de tareas no existe como entidad persistida. Los resultados físicos y la firma apuntando a la URL definitiva quedan abiertos hasta el despliegue autorizado.
