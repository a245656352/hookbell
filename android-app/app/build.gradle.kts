import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val signingPropsFile = rootProject.file("../.signing/keystore.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) {
        FileInputStream(signingPropsFile).use { load(it) }
    }
}

fun signingProp(propName: String, envName: String): String {
    return (System.getenv(envName) ?: signingProps.getProperty(propName) ?: "").trim()
}

val releaseStoreFilePath = signingProp("storeFile", "RUINOTIFY_STORE_FILE")
val releaseStorePassword = signingProp("storePassword", "RUINOTIFY_STORE_PASSWORD")
val releaseKeyAlias = signingProp("keyAlias", "RUINOTIFY_KEY_ALIAS")
val releaseKeyPassword = signingProp("keyPassword", "RUINOTIFY_KEY_PASSWORD")
val defaultServerUrl = signingProp("defaultServerUrl", "RUINOTIFY_DEFAULT_SERVER_URL")
    .trimEnd('/')
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val resolvedKeystoreFile = if (releaseStoreFilePath.isNotEmpty()) {
    val direct = file(releaseStoreFilePath)
    if (direct.exists()) direct else rootProject.file(releaseStoreFilePath)
} else null
val hasReleaseSigning = resolvedKeystoreFile != null &&
    resolvedKeystoreFile.exists() &&
    releaseStorePassword.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty()

android {
    namespace = "com.hookbell.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hookbell.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 11
        versionName = "2.5.1"

        buildConfigField("String", "DEFAULT_SERVER_URL", "\"$defaultServerUrl\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = resolvedKeystoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
