// AGP 9 has built-in Kotlin support, so the kotlin-android plugin is not applied.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The version comes from the repository's VERSION file, so a release is one edit
// rather than two that can disagree. versionCode has to be a monotonically
// increasing integer, so it is derived rather than tracked separately: 1.2.3
// becomes 10203. That holds as long as minor and patch stay under 100.
val versionFile = rootProject.file("VERSION")
val rawVersion = versionFile.takeIf { it.exists() }?.readText()?.trim()
    ?: throw GradleException("VERSION not found at ${versionFile.absolutePath}")
val versionParts = Regex("""^(\d+)\.(\d+)\.(\d+)$""").matchEntire(rawVersion)
    ?: throw GradleException("VERSION must look like 1.2.3, got '$rawVersion'")
val (major, minor, patch) = versionParts.destructured

android {
    namespace = "dev.amrakshay.aaher"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "dev.amrakshay.aaher"
        // Android 8. The app is handed to whoever is sitting at the gift table,
        // which is not reliably a new phone.
        minSdk = 26
        targetSdk = 36
        versionCode = major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt()
        versionName = rawVersion
    }

    // The release key comes from the environment, never from the repository.
    // Without it the release build is simply unsigned, which is what a clone
    // should get; CI checks for the secret and fails rather than publishing one.
    signingConfigs {
        val keystorePath = System.getenv("AAHER_KEYSTORE")
        if (!keystorePath.isNullOrBlank() && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("AAHER_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("AAHER_KEY_ALIAS") ?: "aaher"
                keyPassword = System.getenv("AAHER_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
    }

    kotlin {
        jvmToolchain(21)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)

    testImplementation(libs.junit)
}
