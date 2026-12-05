// thought up by human, coded by ai

// Single source of truth for the app version (scheme YY.MM-Build.XXXb, see docs/releases.md)
val appVersion = "26.12-Build.001b"
val buildCounter = Regex("""Build\.(\d+)""").find(appVersion)!!.groupValues[1].toInt()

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
        // Offset 100 keeps the code above the run numbers used by the old 0.x builds
        versionCode = 100 + buildCounter
        versionName = appVersion
        // Phone CPUs (ARM) only, keeps the APK small
        ndk { abiFilters += setOf("arm64-v8a", "armeabi-v7a") }
    }

    // Fixed release signature when the CI provides a keystore (GitHub secrets),
    // otherwise fall back to the random debug signature
    val keystore = System.getenv("SIGNING_STORE_FILE")
    signingConfigs {
        if (keystore != null) {
            create("fest") {
                storeFile = file(keystore)
                storeType = "pkcs12"
                storePassword = System.getenv("SIGNING_PASSWORD")
                keyAlias = "rollernavi"
                keyPassword = System.getenv("SIGNING_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (keystore != null) "fest" else "debug")
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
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
        buildConfig = true
    }

    // The routing profile lives in /profile and ships as an asset
    sourceSets["main"].assets.srcDirs("src/main/assets", "../profile")

    packaging {
        resources {
            excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/DEPENDENCIES")
        }
    }
}

// BRouter library and lookups.dat are fetched by scripts/hole-brouter.sh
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

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
