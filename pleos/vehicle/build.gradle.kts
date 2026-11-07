plugins { id("com.android.library") }

layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("pleos/vehicle"))
android {
    namespace = "dev.klyves.pleos.vehicle"
    compileSdk = 35
    useLibrary("android.car")
    defaultConfig { minSdk = 28 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies { api("ai.pleos.playground:Vehicle:2.3.2") }
