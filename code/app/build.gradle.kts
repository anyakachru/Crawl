import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firebase: only when code/app/google-services.json exists (it's gitignored).
// Without it the app still builds and simply shows mock deals.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

/* Generated with the assistance of Claude Code */
// The Google Maps / Places API key lives in code/local.properties, which is
// gitignored so the key is never committed. Add a line like:
//     MAPS_API_KEY=AIza...
// If the line is missing, the app still runs using mock data and a
// stand-in map graphic.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val mapsApiKey: String = localProperties.getProperty("MAPS_API_KEY", "")

android {
    namespace = "com.cs407.crawl"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.cs407.crawl"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        /* Generated with the assistance of Claude Code */
        // Makes the key available to AndroidManifest.xml (Maps SDK) and to
        // Kotlin code as BuildConfig.MAPS_API_KEY (Places SDK).
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "MAPS_API_KEY", "\"$mapsApiKey\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true // Enables Jetpack Compose support
        /* Generated with the assistance of Claude Code */
        buildConfig = true // Generates BuildConfig.MAPS_API_KEY
    }
}

dependencies {
    // Core AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Material icons used throughout the UI
    implementation("androidx.compose.material:material-icons-extended")

    // Navigation for Compose
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // Jetpack Compose BOM & UI Libraries
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // ViewModel & Lifecycle Integration for Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")

    /* Generated with the assistance of Claude Code */
    // Google Maps (map + pins) and Places (live Madison bar data)
    implementation(libs.maps.compose)
    implementation(libs.places)
    implementation(libs.kotlinx.coroutines.play.services)

    // Loads bar photos from a URL
    implementation(libs.coil.compose)

    // Firebase Firestore: live deals published by the LLM pipeline
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.firestore)

    // CameraX
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")

    // Testing Dependencies
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // Debugging Tools
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}