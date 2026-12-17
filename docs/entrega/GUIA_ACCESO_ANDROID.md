# Guía de acceso y demostración Android

## Antes de abrir la app

1. Inicia el backend del kit con MySQL y el perfil de examen. La guía de arranque y el script están en el ZIP `docs/kit-usb/Kit-EFT.zip` del repositorio backend.
2. El servidor debe estar escuchando en el PC en el puerto 8080. Conecta el teléfono por USB, habilita depuración USB y autoriza el PC.
3. En PowerShell, desde una ventana con Android Platform Tools, crea el puente USB:

   ```powershell
   adb devices
   adb reverse tcp:8080 tcp:8080
   ```

4. Instala el APK firmado incluido en `entrega/Cloro-EFT-USB.apk`. Si Android Studio ya ve el teléfono, también puedes ejecutar el proyecto desde esa herramienta.

## Iniciar sesión

En la pantalla de AQUA deja desmarcado **Usar modo de demostración local (sin servidor)** para conectarte al backend. La cuenta de Jefatura es `jefatura@example.com`. Usa la clave ficticia que se definió al iniciar el backend como `EXAMEN_CLAVE`; el mismo valor sirve para las cuentas de examen listadas en la guía del backend.

Si la base de examen ya tiene usuarios o empresas, el inicializador no vuelve a crear cuentas ni cambia sus contraseñas. Usa una base nueva y aislada para el ensayo, sin datos reales.

## Recorrido sugerido

- **Puntos:** revisa las granjas y puntos asignados; abre un punto para consultar su historial o registrar una medición.
- **Alertas:** consulta las mediciones fuera del rango y las acciones correctivas disponibles para el rol.
- **Perfil:** revisa datos del usuario y prueba cámara o galería para mostrar una imagen de perfil.
- Cierra sesión y prueba la cuenta **Auditor** para comprobar que consulta información pero no puede registrar cambios.

La app del kit se comunica con el backend por el puente USB; no marques el modo local para esa prueba. El archivo de cuentas del backend explica cómo se crean los cuatro perfiles y qué permisos tiene cada uno.
