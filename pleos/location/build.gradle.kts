plugins { id("com.android.library") }
layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("pleos/location"))
android {
    namespace = "dev.klyves.pleos.location"
    compileSdk = 35
    defaultConfig { minSdk = 28 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    api("ai.pleos.playground:FusedLocation:1.1.3")
    testImplementation("junit:junit:4.13.2")
}
