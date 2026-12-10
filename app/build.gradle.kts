/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

import com.android.build.api.variant.VariantOutputConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val signingFile = file("signing.gradle")
if (signingFile.exists()) apply(from = signingFile)
val signingBetaFile = file("signing-beta.gradle")
if (signingBetaFile.exists()) apply(from = signingBetaFile)

val gitDescribe: String = providers.exec {
    commandLine("git", "describe", "--tags", "--match", "[0-9]*.[0-9]*.[0-9]*", "--always")
}.standardOutput.asText.get().trim().ifEmpty { "3.8.0" }

val buildTimestamp: Long = System.currentTimeMillis()
val versionTag: String = gitDescribe.substringBefore("-")

android {
    namespace = "moe.nec.muable"
    compileSdk = 37
    compileSdkMinor = 2

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }

    defaultConfig {
        minSdk = 24
        targetSdk = 36
        applicationId = "moe.nec.muable"
        versionCode = 3080000
        versionName = gitDescribe

        buildConfigField("long", "TIMESTAMP", "${buildTimestamp}L")
        buildConfigField("String", "VERSIONTAG", "\"$versionTag\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "release"
    productFlavors {
        create("goog") {
            dimension = "release"
            applicationId = "moe.nec.muable"
        }
        create("foss") {
            dimension = "release"
            applicationId = "moe.nec.muable"
        }
        create("donation") {
            dimension = "release"
            applicationId = "moe.nec.muable.donation"
        }
        create("beta") {
            dimension = "release"
            applicationId = "moe.nec.muable.beta"
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("beta")?.let { signingConfig = it }
                ?: signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug {
            versionNameSuffix = "-debug"
            signingConfigs.findByName("beta")?.let { signingConfig = it }
        }
    }

    lint {
        abortOnError = true
        // InvalidPackage is spongycastle-related
        disable += setOf("InvalidPackage", "MissingTranslation")
        explainIssues = true
        ignoreWarnings = false
        quiet = false
    }
}

base {
    archivesName.set("muable")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

androidComponents {
    onVariants(selector().withFlavor("release" to "beta")) { variant ->
        val mainOutput = variant.outputs.firstOrNull {
            it.outputType == VariantOutputConfiguration.OutputType.SINGLE
        }
        mainOutput?.versionCode?.set((System.currentTimeMillis() / 60_000L).toInt())
    }
}

dependencies {
    implementation(project(":libraries:humla"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.jsoup)
    implementation(libs.netcipher)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    testImplementation(libs.junit)
}
