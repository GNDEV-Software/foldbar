plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The version comes from the release, not from this file: the Release workflow passes
// -PappVersion=1.2.3, and a local build takes the latest v* tag (0.0.0 when there is none).
val appVersion: String = providers.gradleProperty("appVersion").orNull
    ?: providers.exec {
        commandLine("git", "describe", "--tags", "--abbrev=0", "--match", "v[0-9]*")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().removePrefix("v").ifEmpty { "0.0.0" }
val versionParts: List<Int> = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(appVersion)
    ?.groupValues?.drop(1)?.map(String::toInt)
    ?.takeIf { (_, minor, patch) -> minor < 100 && patch < 100 }
    ?: error("appVersion must look like 1.2.3 (minor and patch below 100), got '$appVersion'")

android {
    namespace = "dev.foldbar"
    compileSdk = 37 // Material 3 1.5 (the Expressive components) needs it; targetSdk stays put

    defaultConfig {
        applicationId = "dev.foldbar"
        minSdk = 34
        targetSdk = 36
        // 0.3.0 -> 300, 1.2.3 -> 10203: always higher than the last, so Android takes the update.
        // At least 1, for a checkout without tags (CI clones without them).
        versionCode = (versionParts[0] * 10_000 + versionParts[1] * 100 + versionParts[2]).coerceAtLeast(1)
        versionName = appVersion
    }
    signingConfigs {
        // The key every Foldbar build is signed with: the Android debug keystore of the machine that
        // made the first builds. The Release workflow points FOLDBAR_KEYSTORE at its copy of it.
        create("foldbar") {
            storeFile = file(
                providers.environmentVariable("FOLDBAR_KEYSTORE").orNull
                    ?: "${System.getProperty("user.home")}/.android/debug.keystore",
            )
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release {
            // Signed with the same key as the builds already on the phone, so a GitHub release can
            // replace them in place (Android refuses an update signed with another key).
            signingConfig = signingConfigs.getByName("foldbar")
            isMinifyEnabled = false // the Xposed hook is looked up by name
        }
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        // the Material 3 Expressive components are still marked experimental
        optIn.addAll("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi", "androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

dependencies {
    compileOnly(project(":xposed-stubs"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.androidx.window)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.coroutines.test)
}
