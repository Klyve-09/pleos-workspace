plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Each consuming Gradle build owns its outputs, even when both use these sources.
layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("pleos/designsystem"))

android {
    namespace = "dev.klyves.pleos.designsystem"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 28
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(platform("androidx.compose:compose-bom:2026.09.00"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3:1.5.0-rc01")
    testImplementation("junit:junit:4.13.2")
}
