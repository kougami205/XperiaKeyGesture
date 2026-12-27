plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.xperia.keygesture"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.xperia.keygesture"
        minSdk = 28
        targetSdk = 28
        versionCode = 2
        versionName = "0.2.0"
    }
}
