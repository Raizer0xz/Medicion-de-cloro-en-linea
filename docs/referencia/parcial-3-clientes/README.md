# Referencia: Clientes de la parcial 3

Este código se conserva como material de referencia para una futura defensa y
no forma parte de la aplicación activa.

## Android

Las fuentes Kotlin originales están bajo `android/src/main/java/`:

- `domain/model/Cliente.kt`: modelo de respuesta.
- `ui/screens/ListadoClientes.kt`: pantalla que consulta y muestra clientes.

Para reutilizar la pantalla, restaura en `CloroApi` la operación
`GET api/v1/clientes`, vuelve a agregar una ruta `Clientes` a `AppRoutes` y
conecta la pantalla desde `AppNavigation`.
