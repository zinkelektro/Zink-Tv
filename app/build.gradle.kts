plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Public config URL only; do not put tokens or passwords in BuildConfig.
val githubRepository = System.getenv("GITHUB_REPOSITORY")
val remoteConfigUrl = providers.gradleProperty("remoteConfigUrl").orNull
    ?: System.getenv("ZINK_REMOTE_CONFIG_URL")?.takeIf { it.isNotBlank() }
    ?: githubRepository?.let { "https://raw.githubusercontent.com/$it/main/config/servers.json" }
    ?: ""
val escapedConfigUrl = remoteConfigUrl.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "id.zink.elektronik.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.zink.elektronik.tv"
        minSdk = 23
        targetSdk = 35
        versionCode = 3
        versionName = "1.0.2"
        buildConfigField("String", "REMOTE_CONFIG_URL", "\"$escapedConfigUrl\"")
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")

    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
