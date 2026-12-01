plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "pt.ubi.di.pdm.monimed"
    compileSdk = 37

    defaultConfig {
        applicationId = "pt.ubi.di.pdm.monimed"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"\"")
        buildConfigField("String", "POWERSYNC_URL", "\"\"")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.expandProjection", "true")
}

dependencies {
    // AndroidX & Lifecycle
    implementation(libs.bundles.androidx.core)

    // Compose UI & Material 3
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)

    // Room 3
    implementation(libs.bundles.room3)
    ksp(libs.androidx.room3.compiler)

    // PowerSync & Supabase
    implementation(libs.bundles.powersync)
    implementation(platform(libs.supabase.bom))
    implementation(libs.bundles.supabase)

    // Testes
    testImplementation(libs.bundles.unit.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.bundles.android.test)

    // Debug
    debugImplementation(libs.bundles.compose.debug)
}
