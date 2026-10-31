import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Agent selection lives in local.properties (gitignored), so each developer chooses locally.
// Auto preserves the existing Claude/Fake behavior; AGENT_MODE=jev selects TypeSafe explicitly.
val localProperties =
    Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use(::load)
    }
val anthropicApiKey = localProperties.getProperty("ANTHROPIC_API_KEY").orEmpty()
val anthropicModel = localProperties.getProperty("ANTHROPIC_MODEL") ?: "claude-haiku-4-5"
val agentMode = localProperties.getProperty("AGENT_MODE", "auto").trim().lowercase()
val typeSafeApiKey = localProperties.getProperty("TYPESAFE_API_KEY").orEmpty().trim()
val typeSafeModel = localProperties.getProperty("TYPESAFE_MODEL", "jev-1.14.0").trim()

require(agentMode in setOf("auto", "fake", "claude", "jev")) {
    "AGENT_MODE must be auto, fake, claude, or jev in local.properties."
}
require(agentMode != "claude" || anthropicApiKey.isNotBlank()) {
    "AGENT_MODE=claude requires ANTHROPIC_API_KEY in local.properties."
}
require(agentMode != "jev" || typeSafeApiKey.isNotBlank()) {
    "AGENT_MODE=jev requires TYPESAFE_API_KEY in local.properties."
}
require(typeSafeModel.isNotBlank()) { "TYPESAFE_MODEL must not be blank." }

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\""

android {
    namespace = "com.example.a2uisample"

    // The A2UI AARs require compileSdk 37.1 or newer.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.example.a2uisample"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "AGENT_MODE", buildConfigString(agentMode))
        buildConfigField("String", "ANTHROPIC_API_KEY", buildConfigString(anthropicApiKey))
        buildConfigField("String", "ANTHROPIC_MODEL", buildConfigString(anthropicModel))
        buildConfigField("String", "TYPESAFE_API_KEY", buildConfigString(typeSafeApiKey))
        buildConfigField("String", "TYPESAFE_MODEL", buildConfigString(typeSafeModel))
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.a2ui.compose.runtime)
    implementation(libs.a2ui.compose.ui)
    implementation(libs.a2ui.material3)

    implementation(libs.androidx.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.anthropic.java)
    implementation(libs.okhttp)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
