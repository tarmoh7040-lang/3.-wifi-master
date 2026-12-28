plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.khotwtak.wifimaster"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.khotwtak.wifimaster"
        minSdk = 23
        targetSdk = 35
        versionCode = 13
        versionName = "0.10.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-splashscreen:1.0.1")
}
