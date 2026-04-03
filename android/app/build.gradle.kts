plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.parentalcontrol"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.parentalcontrol"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
            applicationIdSuffix = ".debug"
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
        buildConfig = true
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)

    // Hilt - dependency injection
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Retrofit2 - HTTP client
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // OkHttp3 - HTTP client & logging
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    // Gson - JSON serialization
    implementation(libs.gson)

    // Room - local database
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // DataStore - key-value preferences
    implementation(libs.datastore.preferences)

    // Kotlin Coroutines
    implementation(libs.coroutines.android)

    // WorkManager - background task scheduling
    implementation(libs.workmanager.ktx)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)

    // Kotlin Serialization
    implementation(libs.kotlin.serialization.json)

    // Google Play Services - Fused Location Provider
    implementation(libs.play.services.location)

    // RecyclerView + ViewPager2
    implementation(libs.recyclerview)
    implementation(libs.viewpager2)
}
