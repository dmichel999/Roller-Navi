plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "de.rollernavi"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.rollernavi"
        minSdk = 26
        targetSdk = 35
        // In GitHub Actions gesetzt (Laufnummer bzw. Tag), lokal Standardwerte
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "0.1.0-dev"
        // Nur Handy-Prozessoren (ARM), macht die APK deutlich kleiner
        ndk { abiFilters += setOf("arm64-v8a", "armeabi-v7a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Vorläufig: Debug-Signatur. Feste Signatur folgt in Etappe 2.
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

    // Das Rollerprofil liegt im Ordner /profile und wird als Asset mitgeliefert
    sourceSets["main"].assets.srcDirs("src/main/assets", "../profile")

    packaging {
        resources {
            excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/DEPENDENCIES")
        }
    }
}

// BRouter-Bibliothek und lookups.dat werden von scripts/hole-brouter.sh geholt
val pruefeBrouter by tasks.registering {
    doLast {
        val jar = file("libs").listFiles()?.any { it.name.endsWith(".jar") } == true
        val lookups = file("src/main/assets/lookups.dat").exists()
        if (!jar || !lookups) {
            throw GradleException("BRouter fehlt. Bitte zuerst 'bash scripts/hole-brouter.sh' ausführen.")
        }
    }
}
tasks.named("preBuild") { dependsOn(pruefeBrouter) }

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))

    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation("org.maplibre.gl:android-sdk:11.5.2")
}
