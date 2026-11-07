plugins { id("com.android.library") }
layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("pleos/kakaonavi"))
android {
    namespace = "dev.klyves.pleos.kakaonavi"
    compileSdk = 35
    defaultConfig { minSdk = 28 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    api(project(":pleos:location"))
    // The host provides exactly one variant: knsdk (app) OR knsdk_ui (comparison sample).
    compileOnly("com.kakaomobility.knsdk:knsdk:1.12.8-hotfix05") {
        exclude(group = "androidx.test.ext", module = "junit-ktx")
    }
    testImplementation("junit:junit:4.13.2")
}
