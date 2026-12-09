import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        localFile.inputStream().use { load(it) }
    }
}
val apiBaseUrl = localProperties.getProperty(
    "OPENRAILS_API_BASE_URL",
    "https://krsrv.tail416182.ts.net"
).trim().trimEnd('/')
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

android {
    namespace = "com.opencityrail"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.opencityrail"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "0.2.0"

        buildConfigField("String", "OPENRAILS_API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("org.maplibre.gl:android-sdk:13.6.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
