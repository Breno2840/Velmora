plugins {
    id("com.android.application")
}

android {
    namespace = "com.breno2840.velmora"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.breno2840.velmora"
        minSdk = 23
        targetSdk = 36
        versionCode = 39
        versionName = "0.1.0-beta39"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("ANDROID_KEYSTORE_FILE") ?: "release-keystore.jks")
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("com.github.junrar:junrar:8.1.2")
    implementation("com.irurueta:irurueta-android-gl-curl:1.0.1")
    implementation("com.irurueta:irurueta-android-glutils:1.0.9")
}
