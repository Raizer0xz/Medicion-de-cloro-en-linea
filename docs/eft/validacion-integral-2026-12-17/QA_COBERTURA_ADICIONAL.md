# Pruebas adicionales de cobertura

Se añadieron pruebas instrumentadas de asociaciones de sincronización, claves idempotentes por dispositivo y eventos de navegación de MainViewModel.

- `assembleDebugAndroidTest` y `check` aprobaron localmente. Las pruebas nuevas requieren ejecución en emulador o dispositivo.
- [Backend ampliado](https://github.com/Raizer0xz/Backend-Medici-n-de-cloro-en-l-nea/commit/7f1cf0651e57a3ea8e86e8b634b418fb97fa9ca4) aprobó 42/42 pruebas con 93,65 % de líneas y 63,43 % de ramas.
- Se fijó un límite de 20 minutos al paso del emulador para que una ejecución bloqueada termine y publique los informes.

Las cifras de cobertura Android de la entrega anterior están en [QA_REVISIONES.md](QA_REVISIONES.md). La cobertura nueva queda pendiente del resultado de esta ejecución.
