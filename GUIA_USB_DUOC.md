# Medición de cloro en línea · Arranque por USB en Duoc

**Orden de arranque** — MySQL → API → cable USB → Android. Para trabajar con el teléfono no hace falta compartir wifi ni averiguar la IP del PC. Para descargar el proyecto, las dependencias o consultar el clima sí puede hacer falta internet.

## 1. Obtener el kit en Windows

[Descargar Kit-EFT.zip desde el backend](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/raw/refs/heads/kit-eft/docs/kit-usb/Kit-EFT.zip) · [Ver el archivo en GitHub](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/blob/kit-eft/docs/kit-usb/Kit-EFT.zip)

El ZIP incluye el JAR, el APK firmado, los scripts y las fuentes de ambos proyectos. Basta una descarga. Extrae todo en una carpeta corta y escribible, por ejemplo `C:\EFT`. No ejecutes desde dentro del ZIP.

Si prefieres clonar, abre PowerShell en una carpeta nueva y ejecuta lo siguiente. El segundo clon es opcional para consultar Android y su historial.

```powershell
git clone -b kit-eft --single-branch https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea.git backend
Expand-Archive .\backend\docs\kit-usb\Kit-EFT.zip .\EFT
git clone -b kit-eft --single-branch https://github.com/Raizer0xz/Medicion-de-cloro-en-linea.git android
```

**Requisitos** — Java 21 en PATH, MySQL Server 8 en el puerto 3306, acceso a Workbench, Android 8 o superior, cable de datos y Android SDK Platform Tools. Para modificar y compilar desde Android Studio necesitas SDK 37, Build Tools y las dependencias de Gradle. No copies el archivo local.properties de tu casa.

Abre la carpeta extraída donde ves `Iniciar-API.ps1`. Escribe `powershell` en la barra de dirección del Explorador y pulsa Enter. Abre cada terminal de esta guía desde esa misma carpeta.

## 2. Preparar MySQL e iniciar la API

En Workbench conéctate al MySQL del laboratorio. Usa un usuario con permiso para crear y modificar tablas. En una consulta nueva ejecuta una sola vez:

```sql
CREATE DATABASE cloro_examen CHARACTER SET utf8mb4;
```

Usa una base de ensayo vacía. Si ya existe, comprueba su contenido antes de reutilizarla. No borres datos ajenos. Si ya hay empresas o usuarios, el modo examen no reinicia sus claves ni genera las cuentas iniciales.

En la primera terminal:

```powershell
java -version
powershell -File .\Iniciar-API.ps1
```

1. Ingresa el usuario y la contraseña de **MySQL del laboratorio**.
2. Define una **clave ficticia para la app** de 12 a 72 caracteres ASCII. La usarás en las cuatro cuentas de prueba. Evita usar una contraseña personal.
3. Deja abierta esta terminal. Espera que [salud de la API](http://127.0.0.1:8080/actuator/health) muestre `UP`. Puedes revisar las rutas en [Swagger](http://127.0.0.1:8080/swagger-ui/index.html).

## 3. Probar la conexión con el APK firmado

Activa la depuración USB, desbloquea el celular, conecta un solo dispositivo y acepta la autorización de este PC. Cierra cualquier emulador. En la segunda terminal:

```powershell
powershell -File .\Instalar-USB.ps1
```

El script comprueba el APK y la API, conecta el puerto por USB e instala la app. Entra con `jefatura@example.com` y la clave ficticia. Deja **desmarcada** la demostración local. También puedes probar `operario@example.com`, `supervisor@example.com` y `auditor@example.com`.

Para comprobar los cuatro roles desde la terminal, ejecuta `powershell -File .\Verificar-API.ps1`. No añadas opciones de escritura en una base compartida.

## 4. Ejecutar desde Android Studio y hacer cambios en vivo

En la segunda terminal extrae las fuentes incluidas:

```powershell
powershell -File .\Preparar.ps1
```

1. Android Studio → Open → abre `Proyecto\movil` dentro del kit. Abre esa carpeta completa, no solo la subcarpeta app.
2. En el archivo `gradle.properties` de la raíz de esa copia de práctica añade esta línea, con la barra final:

```properties
API_BASE_URL=http://127.0.0.1:8080/
```

3. Sincroniza Gradle. Elige la variante **debug**, el módulo **app** y tu celular. La dirección predeterminada de debug apunta al emulador. La línea anterior la adapta al cable.
4. Si omitiste el paso 3 o reconectaste el cable, ejecuta estos comandos antes de Run:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
if (!(Test-Path $adb)) { $adb = (Get-Command adb.exe).Source }
& $adb devices
& $adb reverse tcp:8080 tcp:8080
& $adb reverse --list
```

5. Pulsa Run. Inicia sesión en la app que acaba de abrir Android Studio. Debug y el APK del kit pueden coexistir. Para mostrar un cambio, vuelve a ejecutar la versión debug.
6. Para ejecutar una prueba, abre `CloroReglasTest.kt` y pulsa Run junto a `clasificaLosLimitesDeLaGuia`. En esa prueba, 6 sigue en advertencia y 6,01 es crítico.

Alternativa automatizada para probar la compilación debug con el celular conectado y la API activa: `powershell -File .\Probar-Android.ps1`.

## 5. Cambiar el backend y verificar el resultado

Abre `Proyecto\api` como proyecto Maven en IntelliJ con JDK 21. Si editas el backend, el JAR ya compilado seguirá teniendo el código anterior. Detén la API con Ctrl+C en su terminal y, desde la carpeta del kit, ejecuta:

```powershell
powershell -File .\Iniciar-API.ps1 -DesdeFuentes
```

Espera la compilación y vuelve a comprobar la salud de la API. Inicia sesión otra vez. Para demostrar el flujo, crea un punto ficticio con código único desde la app, actualiza la lista y contrasta el mismo registro en Swagger y MySQL. Trabaja sobre la copia local y respeta el cierre de entrega del curso.

## Si algo falla

- **No aparece el teléfono** — comprueba que el cable transmita datos, desbloquea la pantalla y acepta la depuración. En `adb devices` debe figurar un dispositivo con estado `device`.
- **La API está UP pero la app no conecta** — repite la redirección USB del paso 4, revisa la URL de debug y desmarca el modo local.
- **La API no inicia** — revisa Java 21, el servicio MySQL, las credenciales, la base y que no haya otra API en 8080.
- **PowerShell bloqueado** — consulta las instrucciones manuales de `EXAMEN_PC.md` dentro del ZIP. Puedes descomprimir `Fuentes\api.zip` y `Fuentes\movil.zip` en las respectivas carpetas de Proyecto.
- **Gradle tarda** — usa el APK del paso 3 para comprobar la conexión mientras termina. Para demostrar modificaciones necesitas las fuentes.

Al terminar detén la API con Ctrl+C, desconecta el teléfono y revoca las autorizaciones de depuración USB del equipo compartido. No necesitas la clave privada de firma para este procedimiento.

