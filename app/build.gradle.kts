import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.pantryassistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.pantryassistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // Google Places API key for the "nearby supermarkets" feature.
        // Put MAPS_API_KEY=... in local.properties (that file is not uploaded to GitHub).
        // Without a key the app falls back to free OpenStreetMap data.
        val localProps = Properties().apply {
            val file = rootProject.file("local.properties")
            if (file.exists()) file.inputStream().use { load(it) }
        }
        buildConfigField("String", "MAPS_API_KEY", "\"${localProps.getProperty("MAPS_API_KEY", "")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)

    // Location feature: geofences + current location (Google Play services)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)
    // Play services pulls in an old Fragment library; this newer one is needed by the permission-request API.
    implementation(libs.androidx.fragment)
    // Nearby supermarkets: Retrofit + Gson (Network Requests deck)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    // Recipes ("What can I cook?"): Coil loads the recipe photos from TheMealDB
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
}
