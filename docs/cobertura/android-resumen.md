# Cobertura Android · kit-eft

Suite ejecutada localmente sobre el código de `kit-eft` con Gradle y JaCoCo. Las pruebas solo agregan validaciones; las fuentes de producción no se modificaron.

- **35 pruebas unitarias aprobadas**, 0 fallidas, en 9 clases.
- **Reglas y validaciones de dominio seleccionadas:** 100 % de líneas (90/90). La tarea `jacocoDomainRulesVerification`, con umbral del 80 %, pasa.
- **Todas las clases de producción incluidas en el reporte Android:** 4,24 % de líneas (214/5.045). Este porcentaje global no alcanza 80 %.
- Ocho casos de `FlujoMedicionTest` se portaron desde `entrega/original-pc` y pasaron con los modelos del kit; se añadieron pruebas de roles, coordenadas, códigos climáticos y validación de nombre/clave.
- `android-dominio.xml` mide el alcance de reglas; `android-unitarias.xml` mide todas las clases Android incluidas.

El APK QA revisado en el Moto se compiló desde el mismo código de producción; las modificaciones posteriores fueron solo a pruebas y reportes.
