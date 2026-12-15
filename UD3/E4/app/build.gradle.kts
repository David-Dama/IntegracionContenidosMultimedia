plugins {
    id("com.android.application")
}

android {
    namespace = "com.david.ud3.e4grabadora"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.david.ud3.e4grabadora"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}
