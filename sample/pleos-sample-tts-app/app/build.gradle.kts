plugins {
    id("com.android.application")
}

android {
    namespace = "dev.pleosws.ttssample"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.pleosws.ttssample"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":pleos:tts"))
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
