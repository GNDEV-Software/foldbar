import java.util.Properties

// Compile-only copy of the legacy Xposed API. Never packaged: the framework supplies the real classes.
plugins {
    `java-library`
}

val sdkDir: String = Properties().apply {
    rootProject.file("local.properties").inputStream().use { load(it) }
}.getProperty("sdk.dir")

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    compileOnly(files("$sdkDir/platforms/android-36/android.jar"))
}
