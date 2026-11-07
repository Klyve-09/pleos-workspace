plugins { id("com.android.library") }

layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("pleos/stt"))
android {
    namespace = "dev.klyves.pleos.stt"
    compileSdk = 35
    defaultConfig { minSdk = 28 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies { implementation("ai.pleos.playground:SpeechToText:3.3.1") }
