import org.gradle.api.GradleException

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
}

// Release signing is supplied at build time. Never commit an upload keystore or passwords.
val uploadKeystorePath = providers.environmentVariable("DJRAHAT_UPLOAD_KEYSTORE").orNull
val uploadKeyAlias = providers.environmentVariable("DJRAHAT_UPLOAD_KEY_ALIAS").orNull
val uploadStorePassword = providers.environmentVariable("DJRAHAT_UPLOAD_STORE_PASSWORD").orNull
val uploadKeyPassword = providers.environmentVariable("DJRAHAT_UPLOAD_KEY_PASSWORD").orNull

val signingValues = listOf(
    uploadKeystorePath,
    uploadKeyAlias,
    uploadStorePassword,
    uploadKeyPassword
)
val hasAnySigningValue = signingValues.any { !it.isNullOrBlank() }
val hasCompleteSigningValues = signingValues.all { !it.isNullOrBlank() }

if (hasAnySigningValue && !hasCompleteSigningValues) {
    throw GradleException(
        "Release signing is only partially configured. Set all four DJRAHAT_UPLOAD_* variables or none."
    )
}

val uploadKeystoreFile = uploadKeystorePath
    ?.takeIf { it.isNotBlank() }
    ?.let { file(it) }

if (hasCompleteSigningValues && uploadKeystoreFile?.isFile != true) {
    throw GradleException("DJRAHAT_UPLOAD_KEYSTORE does not point to an existing keystore file.")
}

android {
    namespace = "com.djrahat.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.djrahat.app"
        minSdk = 23
        targetSdk = 36
        versionCode = 31
        versionName = "1.3.0"
    }

    signingConfigs {
        create("release") {
            if (hasCompleteSigningValues) {
                storeFile = requireNotNull(uploadKeystoreFile)
                storePassword = requireNotNull(uploadStorePassword)
                keyAlias = requireNotNull(uploadKeyAlias)
                keyPassword = requireNotNull(uploadKeyPassword)
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            if (hasCompleteSigningValues) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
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
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
