plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.ud3.e2"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.ud3.e2"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

