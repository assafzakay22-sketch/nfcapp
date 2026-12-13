plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.nfcpay"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.nfcpay"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        // Emulator -> host machine. Use your real server URL on a device.
        buildConfigField("String", "BACKEND_URL", "\"http://10.0.2.2:4242\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("com.stripe:stripeterminal-taptopay:4.0.0")
    implementation("com.stripe:stripeterminal-core:4.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
}
