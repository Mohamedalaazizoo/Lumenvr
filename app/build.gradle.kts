plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.lumen.vr"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.lumen.vr"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1-phase1"
    }
    buildTypes {
        // Test signing only; use your own keystore before publishing.
        getByName("release") { signingConfig = signingConfigs.getByName("debug") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
