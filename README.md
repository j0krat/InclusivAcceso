# InclusivAcceso

[Leer en español](README.es.md)

InclusivAcceso is a native Android app written in Kotlin that helps people find nearby places with wheelchair access information.

## Features

- Search OpenStreetMap for places within 3 km of your location.
- Filter for places with full access reported and search by name or category.
- View reported accessibility, distance and available place details.
- Save favorites on the device and open directions in a maps app.
- Switch between English and Spanish using the **Language** button.

## Getting started

Open the project in Android Studio with a compatible JDK and Android SDK 36. Sync Gradle and run the `app` module on Android 8 or newer. Location permission and an internet connection are required for nearby searches.

You can also build and test from the command line with the Gradle wrapper.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On Windows, use `gradlew.bat`. The debug APK is generated under `app/build/outputs/apk/debug/`.

## Install the test APK

Download [InclusivAcceso-debug.apk](releases/InclusivAcceso-debug.apk) to your Android device, open it and follow the installation prompts. Android may ask you to allow installation from the app that opened the file.

This is a debug build for testing. A signed release build and device testing are needed for distribution.

## Data and privacy

Place information comes from OpenStreetMap contributors. The app sends your location coordinates to the public Overpass service when you search. Favorites are stored on the device. Community data may be incomplete or outdated, so confirm access conditions before visiting. Place names and descriptions are provided by contributors and are not automatically translated.

## Project materials

- [Test report](TEST_REPORT.md)
- [Interface mockups](mockups/inclusivacceso.png)
- [Spanish README](README.es.md)
