import java.util.Properties

// Compile-only copy of the legacy Xposed API. Never packaged: the framework supplies the real classes.
plugins {
    `java-library`
}

// local.properties on a developer machine; ANDROID_HOME on CI, where that file does not exist
val sdkDir: String = rootProject.file("local.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use { load(it) } }.getProperty("sdk.dir") }
    ?: System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    ?: error("Android SDK not found: set sdk.dir in local.properties or ANDROID_HOME")

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    compileOnly(files("$sdkDir/platforms/android-36/android.jar"))
}
