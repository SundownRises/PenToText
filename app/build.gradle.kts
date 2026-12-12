plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.pentotext"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.pentotext"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
        // arm64 for the tablet; x86_64 only so the APK also runs in the Android emulator.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    buildTypes {
        release {
            // Personal sideloaded build: signed with the local debug key, no shrinking.
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

// The built-in Excalidraw is compiled from excalidraw-web/ and isn't checked in.
val checkExcalidrawBundle by tasks.registering {
    val index = file("src/main/assets/excalidraw/index.html")
    doLast {
        if (!index.exists()) {
            throw GradleException(
                "The built-in Excalidraw is missing. Run `npm install` and `npm run build` in excalidraw-web/ first."
            )
        }
    }
}
tasks.named("preBuild") { dependsOn(checkExcalidrawBundle) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Play services pull in an old Fragment that breaks activity-result callbacks.
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")

    implementation("androidx.graphics:graphics-core:1.0.4")
    implementation("androidx.webkit:webkit:1.12.1")

    implementation("com.google.mlkit:digital-ink-recognition:18.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
}
