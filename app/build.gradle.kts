plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val signingPath = System.getenv("SFP_SIGNING_FILE")
val signingPassword = System.getenv("SFP_SIGNING_PASSWORD")

android {
    namespace = "com.techwadh.stockfinderpro"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.techwadh.stockfinderpro"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0"
    }

    // Only trusted CI builds receive the persistent development keystore.
    if (!signingPath.isNullOrBlank() && !signingPassword.isNullOrBlank()) {
        signingConfigs.create("persistentDevelopment") {
            storeFile = file(signingPath)
            storeType = "PKCS12"
            storePassword = signingPassword
            keyAlias = "stockfinderpro"
            keyPassword = signingPassword
        }
        buildTypes.getByName("debug") {
            signingConfig = signingConfigs.getByName("persistentDevelopment")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
}
