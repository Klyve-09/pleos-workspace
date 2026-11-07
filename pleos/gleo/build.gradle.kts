plugins {
    id("com.android.library")
}

// Keep outputs separate when independent sample and app builds share these sources.
layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("pleos/gleo"))

android {
    namespace = "dev.klyves.pleos.gleo"
    compileSdk = 35
    defaultConfig {
        minSdk = 28
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
