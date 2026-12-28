plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Auf GitHub zaehlt die Build-Nummer hoch, daran erkennt die App neue Versionen
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1

android {
    namespace = "de.quadled.nowbar.livesync"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.quadled.nowbar.livesync"
        minSdk = 36
        targetSdk = 36
        versionCode = buildNumber
        versionName = "1.1.$buildNumber"
    }

    // Fester Pfad: Android sucht den Debug-Schluessel sonst je nach System woanders
    System.getenv("LIVESYNC_KEYSTORE")?.let { path ->
        signingConfigs.getByName("debug").storeFile = file(path)
    }

    flavorDimensions += "variant"
    productFlavors {
        create("standard") {
            dimension = "variant"
            buildConfigField("boolean", "SAMSUNG_BRIDGE", "false")
            buildConfigField("String", "UPDATE_ASSET", "\"LiveSync.apk\"")
        }
        // Samsungs Now Bar prueft den Paketnamen. Wie LiveBridge nutzt diese Version
        // deshalb den Namen einer App von Samsungs Liste. Kann nicht neben LiveBridge
        // (Samsung) oder der App KakaoNavi installiert sein.
        create("samsung") {
            dimension = "variant"
            applicationId = "com.locnall.KimGiSa"
            buildConfigField("boolean", "SAMSUNG_BRIDGE", "true")
            buildConfigField("String", "UPDATE_ASSET", "\"Samsung-LiveSync.apk\"")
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
    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        release {
            // Gleicher Schluessel wie bisher, damit Updates drueber installiert werden koennen
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
