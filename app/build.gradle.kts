plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val aurexKeystorePath = providers.environmentVariable("AUREX_KEYSTORE_PATH").orNull
val aurexKeystorePassword = providers.environmentVariable("AUREX_KEYSTORE_PASSWORD").orNull
val aurexKeyAlias = providers.environmentVariable("AUREX_KEY_ALIAS").orNull
val aurexKeyPassword = providers.environmentVariable("AUREX_KEY_PASSWORD").orNull

android {
    namespace = "com.aurex.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.aurex.app"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.environmentVariable("AUREX_VERSION_CODE").orNull?.toIntOrNull() ?: 1
        versionName = providers.environmentVariable("AUREX_VERSION_NAME").orNull ?: "0.1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file(aurexKeystorePath ?: "missing-aurex-release-key.jks")
            storePassword = aurexKeystorePassword ?: ""
            keyAlias = aurexKeyAlias ?: ""
            keyPassword = aurexKeyPassword ?: ""
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(project(":patcher"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
