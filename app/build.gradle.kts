// AGP 9 has built-in Kotlin support, so the kotlin-android plugin is not applied.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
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
        // Android 7.0. The app is handed to whoever is sitting at the gift
        // table, which is not reliably a new phone — so this is the lowest API
        // the dependencies allow, not a comfortable number. CameraX 1.7 and
        // navigation-compose 2.10 both declare minSdk 24 and the manifest
        // merger refuses anything lower; see docs/compatibility.md.
        minSdk = 24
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

    // java.time is used throughout (function dates, export timestamps, photo
    // folder names) and only exists in the platform from API 26. Desugaring
    // supplies it on 24 and 25 rather than forcing a second date API into the
    // code for the sake of two API levels.
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }

    // Robolectric needs the real android resources and manifest to stand up an
    // Android runtime on the JVM. Without this the Room tests cannot open a
    // database and fail with a confusing "not mocked" error instead.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    kotlin {
        jvmToolchain(21)
    }
}

// The schema is exported to app/schemas and committed. Room needs the previous
// schema to generate and test a migration, and the day that matters is the day
// someone has real envelopes in a database on their phone.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

// Robolectric fetches an android-all jar on first run through an embedded Maven
// resolver, which reads ~/.m2/settings.xml. A <localRepository> written with a
// "${'$'}{user.home}" placeholder is expanded by Maven itself but NOT by that resolver,
// so it takes the placeholder literally and writes a 144 MB directory of that
// name inside app/. Pin the local repository to a real absolute path instead;
// this is also what CI caches rather than re-downloading each run.
tasks.withType<Test>().configureEach {
    systemProperty(
        "maven.repo.local",
        File(System.getProperty("user.home"), ".m2/repository").absolutePath,
    )
}


dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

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

    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
