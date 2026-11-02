plugins {
    `kotlin-dsl`
}

repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.serialization.gradle.plugin)
    implementation(libs.kotlin.parcelize.gradle.plugin)
    implementation(libs.dokka.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("libraryConvention") {
            id = "kakao.sdk.library"
            implementationClass = "buildlogic.LibraryConventionPlugin"
        }

        register("obfuscatedLibraryConvention") {
            id = "kakao.sdk.library.obfuscated"
            implementationClass = "buildlogic.ObfuscatedLibraryConventionPlugin"
        }

        register("projectConvention") {
            id = "kakao.sdk.project"
            implementationClass = "buildlogic.ProjectConventionPlugin"
        }

        register("dokkaConvention") {
            id = "kakao.sdk.dokka"
            implementationClass = "buildlogic.DokkaConventionPlugin"
        }

        register("sampleSharedConvention") {
            id = "kakao.sdk.sample.shared"
            implementationClass = "buildlogic.SampleSharedConventionPlugin"
        }

        register("sampleAppConvention") {
            id = "kakao.sdk.sample.app"
            implementationClass = "buildlogic.SampleAppConventionPlugin"
        }
    }
}
