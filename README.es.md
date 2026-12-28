# InclusivAcceso

[Read in English](README.md)

La app permite cambiar entre español e inglés desde el botón **Idioma**.

Aplicación Android nativa en Kotlin para localizar lugares con información de acceso para sillas de ruedas.

## Ejecutar
Abre la carpeta raíz en Android Studio con JDK 17 o superior y Android SDK 36. Sincroniza Gradle y ejecuta el módulo app en un dispositivo o emulador Android 8 o superior. Se requiere conexión a Internet para buscar y ubicación del dispositivo para localizar lugares cercanos. En Android 8 y 9 la búsqueda requiere una ubicación reciente disponible en el dispositivo.

## Uso
Pulsa «Usar mi ubicación» y concede el permiso. La búsqueda consulta OpenStreetMap en un radio de 3 km. Puedes filtrar por acceso completo, buscar por nombre o tipo, guardar favoritos localmente y abrir indicaciones en una aplicación de mapas.

Los datos son colaborativos y pueden estar incompletos o desactualizados. Confirma las condiciones antes de desplazarte. La consulta envía las coordenadas al servicio público Overpass. Los favoritos se guardan en el dispositivo.

## Compilación
Con Gradle 9.6 y JDK compatible ejecuta gradle :app:assembleDebug. El APK se genera en app/build/outputs/apk/debug/. Para publicar, configura la firma de lanzamiento y realiza pruebas en dispositivos y con lectores de pantalla.

## APK de prueba
El archivo "releases/InclusivAcceso-debug.apk" es una compilación de depuración para instalar en Android. No está preparado para publicación en Google Play.
