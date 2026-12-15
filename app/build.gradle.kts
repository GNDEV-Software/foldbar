plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The version comes from the release, not from this file: the Release workflow passes
// -PappVersion=1.2.3 (a pre-release for testing: 1.2.3-dev.4), and a local build takes the latest
// v* tag (0.0.0 when there is none).
val appVersion: String = providers.gradleProperty("appVersion").orNull
    ?: providers.exec {
        commandLine("git", "describe", "--tags", "--abbrev=0", "--match", "v[0-9]*")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().removePrefix("v").ifEmpty { "0.0.0" }
val (appMajor, appMinor, appPatch, appDev) = Regex("""(\d+)\.(\d+)\.(\d+)(?:-dev\.(\d+))?""").matchEntire(appVersion)
    ?.destructured
    ?: error("appVersion must look like 1.2.3 or 1.2.3-dev.4, got '$appVersion'")
// 0.4.0 -> 40099, 0.5.0-dev.3 -> 50003, 0.5.0 -> 50099, 1.2.3 -> 1020399: a dev build sits between the
// release before it and its own release, so every build can update the one before it.
val appVersionCode: Int = run {
    val dev = appDev.toIntOrNull()
    require(appMinor.toInt() < 100 && appPatch.toInt() < 100 && (dev ?: 0) < 99 && appMajor.toInt() < 2000) {
        "appVersion '$appVersion' is out of range (minor, patch and dev number below 100)"
    }
    ((appMajor.toInt() * 100 + appMinor.toInt()) * 100 + appPatch.toInt()) * 100 + (dev ?: 99)
}

val foldbarKeystore: File = file(
    providers.environmentVariable("FOLDBAR_KEYSTORE").orNull
        ?: "${System.getProperty("user.home")}/.android/debug.keystore",
)

android {
    namespace = "dev.foldbar"
    compileSdk = 37 // Material 3 1.5 (the Expressive components) needs it; targetSdk stays put

    defaultConfig {
        applicationId = "dev.foldbar"
        minSdk = 34
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
    }
    signingConfigs {
        // The key every Foldbar build is signed with: the Android debug keystore of the machine that
        // made the first builds. The Release workflow points FOLDBAR_KEYSTORE at its copy of it.
        create("foldbar") {
            storeFile = foldbarKeystore
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug {
            // dev (pre-release) builds are debug builds, signed with the same key so they update in place;
            // where that key is not at hand (CI of a pull request) the usual debug key is used
            if (foldbarKeystore.exists()) signingConfig = signingConfigs.getByName("foldbar")
        }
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
