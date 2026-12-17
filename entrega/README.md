# APK firmado de evaluación

El [APK de evaluación por USB](MedicionCloro-USB.apk) del 12 de diciembre de 2026 se comprobó con `apksigner`. La firma v2 y el [SHA-256 de entrega](MedicionCloro-USB.apk.sha256) coinciden con el archivo. El paquete de evaluación `com.example.medicindecloroenlnea.usb` pertenece a la variante Android USB, con su [mecanismo de compilación y firma](https://github.com/Raizer0xz/Medicion-de-cloro-en-linea/tree/feat/cobertura-eft#apk-firmado).

Para demostrarlo con el backend en el puerto 8080 del computador, conecta un teléfono con depuración USB habilitada y ejecuta desde la raíz del proyecto:

```powershell
adb devices -l
adb reverse tcp:8080 tcp:8080
adb install -r .\entrega\MedicionCloro-USB.apk
apksigner verify --verbose --print-certs .\entrega\MedicionCloro-USB.apk
Get-FileHash .\entrega\MedicionCloro-USB.apk -Algorithm SHA256
```

El acceso desde redes móviles requiere un APK configurado para la URL pública HTTPS del backend de evaluación y una PWA publicada. Esta versión USB se usa para la demostración local.

## Código de la variante USB

El [parche de Omar Piña](fuentes-usb-53dd524.patch) contiene el cambio
`53dd524`, que conserva el historial en Room y valida la gestión de puntos.
Parte de `dc3d54c0489579ec26d3e61c5c1fbf9d0e6b6a5e`, la versión USB
publicada. El APK y el archivo SHA-256 coinciden con el contenido del commit
local USB `5a28d2c`.

Para revisar el cambio con su autor original desde la raíz Android, usa una
copia de trabajo separada:

```powershell
$parche = (Resolve-Path .\entrega\fuentes-usb-53dd524.patch).Path
git fetch origin feat/cobertura-eft
git worktree add --detach ..\cloro-usb-revision dc3d54c0489579ec26d3e61c5c1fbf9d0e6b6a5e
git -C ..\cloro-usb-revision am $parche
```
