import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.navigation.safeargs)
    alias(libs.plugins.room)
}

fun asBuildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties()
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}
val mapsApiKey = localProperties.getProperty("MAPS_API_KEY", "")
val configuredReleaseBaseUrl = localProperties.getProperty("API_BASE_URL")?.trim()
val releaseBaseUrl = if (configuredReleaseBaseUrl.isNullOrBlank()) {
    logger.warn("API_BASE_URL is not set in android/local.properties; Release will use https://example.invalid/.")
    "https://example.invalid/"
} else {
    configuredReleaseBaseUrl
}

if (!releaseBaseUrl.startsWith("https://", ignoreCase = true)) {
    throw GradleException("API_BASE_URL must use HTTPS.")
}

android {
    namespace = "vn.edu.course.chat"
    compileSdk = 36

    defaultConfig {
        applicationId = "vn.edu.course.chat"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "MAPS_API_KEY", asBuildConfigString(mapsApiKey))
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
    }

    buildTypes {
        debug {
            val debugBaseUrl = if (!configuredReleaseBaseUrl.isNullOrBlank()) {
                configuredReleaseBaseUrl
            } else {
                "http://10.0.2.2:8080/"
            }
            buildConfigField(
                "String",
                "BASE_URL",
                asBuildConfigString(debugBaseUrl)
            )
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "BASE_URL", asBuildConfigString(releaseBaseUrl))
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        viewBinding = true
        buildConfig = true
    }
    room {
        schemaDirectory("$projectDir/schemas")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.recyclerview)

    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)

    implementation(libs.androidx.navigation.fragment)
    implementation(libs.androidx.navigation.ui)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    annotationProcessor(libs.androidx.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
