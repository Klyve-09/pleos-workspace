import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Secrets stay in the workspace-level, gitignored file, never in BuildConfig or assets.
val signingPropertiesFile = rootProject.file("../keystore.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) signingPropertiesFile.inputStream().use(::load)
}
val hasReleaseSigning = signingPropertiesFile.isFile

android {
    namespace = "dev.pleosws.ganeunjung"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.pleosws.ganeunjung"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                fun requiredProperty(name: String): String =
                    requireNotNull(signingProperties.getProperty(name)?.takeIf(String::isNotBlank)) {
                        "Missing $name in workspace keystore.properties."
                    }

                val configuredPath = requiredProperty("storeFile")
                val expandedPath = if (configuredPath.startsWith("~/")) {
                    System.getProperty("user.home") + configuredPath.removePrefix("~")
                } else {
                    configuredPath
                }
                storeFile = signingPropertiesFile.parentFile.resolve(expandedPath)
                storePassword = requiredProperty("storePassword")
                keyAlias = requiredProperty("keyAlias")
                keyPassword = requiredProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
        }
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
    implementation(project(":pleos:designsystem"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.a2ui.compose.runtime)
    implementation(libs.a2ui.compose.ui)
    implementation(libs.a2ui.material3)
    implementation(libs.pleos.vehicle)
    implementation(libs.pleos.navi.helper)
    implementation(libs.pleos.fused.location)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

// Keep unsigned development output out of the submission directory.
tasks.register("exportReleaseApk") {
    group = "distribution"
    description = "Copy the signed release APK to apk/<teamName>_가는중_release.apk."
    dependsOn("assembleRelease")
    val teamName = providers.gradleProperty("teamName")
    val signedApk = layout.buildDirectory.file("outputs/apk/release/app-release.apk")
    doLast {
        check(hasReleaseSigning) { "Configure workspace keystore.properties before exporting." }
        val name = teamName.orNull.orEmpty()
        check(name.isNotBlank() && name !in setOf(".", "..") && name.none { it == '/' || it == '\\' }) {
            "Specify a team name without path separators: -PteamName=<teamName>"
        }
        check(signedApk.get().asFile.isFile) { "Signed release APK was not generated." }
        copy {
            from(signedApk)
            into(rootProject.file("../apk"))
            rename { "${name}_가는중_release.apk" }
        }
    }
}
