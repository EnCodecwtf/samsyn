plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Byggnumret från GitHub Actions blir versionsnummer, så att varje ny APK kan installeras ovanpå den gamla.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "se.samsyn.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "se.samsyn.app"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
    }

    // Samma nyckel vid varje bygge, annars vägrar Android att uppdatera appen.
    // Det är en enkel testnyckel för privat bruk, inte en nyckel för Google Play.
    signingConfigs {
        create("shared") {
            storeFile = rootProject.file("signing/samsyn-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
