# Informe de pruebas de InclusivAcceso

## Resultados verificados

| Prueba | Resultado |
|---|---|
| Compilación Kotlin y generación del APK de depuración | Correcta |
| Búsqueda por nombre y tipo | Correcta |
| Búsqueda vacía y sin coincidencias | Correcta |
| Filtro de acceso completo | Correcto |
| Inclusión de acceso limitado sin filtro | Correcta |
| Etiquetas de accesibilidad | Correctas |
| Android Lint | Finalizó sin errores, con advertencias |

Las 7 pruebas unitarias pasaron sin fallos ni omisiones. El análisis estático registró 12 advertencias, entre ellas la ausencia de icono propio y textos definidos directamente en código.

## Pruebas pendientes

No se pudo iniciar el emulador porque falta el controlador de virtualización de Android. Por ello no se verificaron en ejecución la interfaz, los permisos, la ubicación, la persistencia de favoritos ni las indicaciones.

Una consulta de prueba al servicio Overpass desde el equipo recibió un rechazo de conexión. No se pudo verificar la búsqueda con datos reales desde Android. Este resultado no demuestra que el servicio falle en una red con acceso.

## Artefactos

- APK: app/build/outputs/apk/debug/app-debug.apk
- Informe Lint: app/build/reports/lint-results-debug.html
- Resultados unitarios: app/build/test-results/testDebugUnitTest/

## Repetir

Con Android SDK 36 y Gradle configurados, ejecutar `gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`. Para la prueba completa se necesita un dispositivo Android o un emulador operativo con conexión y ubicación habilitadas.
