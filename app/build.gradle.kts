plugins {
    id("com.android.application")
}

android {
    namespace = "com.breno2840.velmora"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.breno2840.velmora"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-beta01"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.core:core-ktx:1.17.0")
}
