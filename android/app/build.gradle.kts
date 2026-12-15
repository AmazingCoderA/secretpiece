plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "dev.secretpiece.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.secretpiece.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 43
        versionName = "1.32.1"
    }

    signingConfigs {
        create("release") {
            // CI injects a stable keystore. Without it, local builds fall back
            // to the debug key (fine for testing, but not for updates).
            val storePath = System.getenv("SP_ANDROID_KEYSTORE")
            if (!storePath.isNullOrBlank() && file(storePath).exists()) {
                storeFile = file(storePath)
                storePassword = System.getenv("SP_ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SP_ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("SP_ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val storePath = System.getenv("SP_ANDROID_KEYSTORE")
            signingConfig = if (
                !storePath.isNullOrBlank() && file(storePath).exists()
            ) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.jcraft:jsch:0.1.55")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
