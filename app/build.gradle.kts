import java.util.Properties
import org.gradle.kotlin.dsl.implementation

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.retrofutur"
    // Utilise un nombre simple ici pour la stabilité
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.retrofutur"
        minSdk = 24
        // Aligné sur le compileSdk
        targetSdk = 34
        versionCode = 9
        versionName = "3.5.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Personal signing key, kept OUTSIDE the repo (../../cles, next to the project folders).
    // Same key on every computer = updates install without uninstalling (no data loss).
    // Without the key (e.g. on a CI), builds fall back to the development key.
    val keystoreFile = rootProject.file("../cles/keystore.properties")
    val keystore = Properties().apply { if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) } }
    if (!keystore.isEmpty) {
        signingConfigs {
            create("personal") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            if (!keystore.isEmpty) signingConfig = signingConfigs.getByName("personal")
        }
        release {
            if (!keystore.isEmpty) signingConfig = signingConfigs.getByName("personal")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        // java.time on Android < 8 (AGENDA panel)
        isCoreLibraryDesugaringEnabled = true
        // On force Java 17 ici
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        // On force Kotlin à viser le même moteur Java
        jvmTarget = "17"
    }


    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // Robolectric needs the merged resources and manifest
            isIncludeAndroidResources = true
        }
    }
}
// Ce bloc est LE verrou final : il dit à Gradle de ne même pas chercher ailleurs
kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2023.08.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.0")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    // SNCF real time (GTFS-RT, protobuf)
    implementation("com.google.transit:gtfs-realtime-bindings:0.0.4")
    // Refresh of the day and of the lock screen in the background
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation(platform("androidx.compose:compose-bom:2023.08.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}