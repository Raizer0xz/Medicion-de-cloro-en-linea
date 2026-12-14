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
