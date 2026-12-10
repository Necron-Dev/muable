buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // Align AGP's built-in Kotlin toolchain with our version catalog so Java 25 is supported
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.compose.compiler) apply false
}
