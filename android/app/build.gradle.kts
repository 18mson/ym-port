import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing (Fase 0.5): when android/keystore.properties exists (never
// committed — see .gitignore), release builds are signed with it; without
// it they stay unsigned exactly as before. Properties: storeFile (relative
// to android/ or absolute), storePassword, keyAlias, keyPassword.
val keystorePropsFile = rootProject.file("keystore.properties")
val releaseProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val hasReleaseSigning = releaseProps.containsKey("storeFile")

android {
    namespace = "com.ymport"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ymport"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0"
        // libytm_core.so is only built for arm64-v8a; keep the APK to that ABI
        // (also keeps the bundled ONNX Runtime to its arm64 library).
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    // Extract .so files at install, so Sing's Rust core can dlopen the bundled
    // ONNX Runtime by path in the app's native library dir (with modern packaging
    // the libraries stay in the APK and only System.loadLibrary can reach them).
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = rootProject.file(releaseProps.getProperty("storeFile"))
                storePassword = releaseProps.getProperty("storePassword")
                keyAlias = releaseProps.getProperty("keyAlias")
                keyPassword = releaseProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
            // R8/minify stays off until a device-validated keep-rules pass
            // over the UniFFI/JNA surface exists (see IMPROVEMENT_PLAN Fase 0.5).
            isMinifyEnabled = false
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

    lint {
        // AGP 8.7.3's lint-vital crashes parsing build-tools 37.1
        // ("For input string: 37.1") on this machine; release builds would
        // never complete. Re-enable when AGP is upgraded past that bug.
        // `lintDebug` still runs the full lint on demand.
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.11.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.0")
    implementation("androidx.media3:media3-session:1.5.0")
    implementation("net.java.dev.jna:jna:5.15.0@aar")
    // Bundled ONNX Runtime for Sing (the Rust core load-dylibs it in-process);
    // the separation model itself is downloaded on demand like upstream.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.24.3")
    testImplementation("junit:junit:4.13.2")
}
