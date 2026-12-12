plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Version kommt aus der CI (GitHub Actions); lokal Fallback.
val daylaVersionName: String = System.getenv("VERSION_NAME") ?: "0.1.0"
val daylaVersionCode: Int = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1

android {
    namespace = "at.b05.dayla"
    compileSdk = 35

    defaultConfig {
        applicationId = "at.b05.dayla"
        minSdk = 29          // Android 10
        targetSdk = 34
        versionCode = daylaVersionCode
        versionName = daylaVersionName
        buildConfigField("String", "UPDATE_REPO", "\"b05at/DAYLA\"")
    }

    signingConfigs {
        create("release") {
            // Fester Repo-Schlüssel (immer derselbe, sonst klappen In-App-Updates nicht).
            // Optional eigener Schlüssel über GitHub-Secrets.
            val ks = System.getenv("DAYLA_KEYSTORE_FILE")
            storeFile = if (ks != null) file(ks) else rootProject.file("keystore/dayla.jks")
            storePassword = System.getenv("DAYLA_KEYSTORE_PASSWORD") ?: "dayladayla"
            keyAlias = System.getenv("DAYLA_KEY_ALIAS") ?: "dayla"
            keyPassword = System.getenv("DAYLA_KEY_PASSWORD") ?: "dayladayla"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
