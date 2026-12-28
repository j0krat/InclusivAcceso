plugins { id("com.android.application") }
android {
    namespace = "org.inclusiv.acceso"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.inclusiv.acceso"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
