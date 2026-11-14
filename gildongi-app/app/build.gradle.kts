import com.google.android.gms.oss.licenses.plugin.LicensesTask
import groovy.json.JsonOutput
import java.util.Properties
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.spdx.sbom)
    alias(libs.plugins.google.oss.licenses)
}

// Signing credentials stay in the workspace's gitignored keystore directory.
val signingPropertiesFile = rootProject.file("../keystore/keystore.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) signingPropertiesFile.inputStream().use(::load)
}
val hasReleaseSigning = signingPropertiesFile.isFile
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use(::load)
}
val kakaoNativeAppKey = localProperties.getProperty("kakao.nativeAppKey", "")
val demoRecommendationSettings = listOf(
    "TYPESAFE_API_KEY",
    "TYPESAFE_MODEL",
    "ANTHROPIC_API_KEY",
    "ANTHROPIC_MODEL",
    "TOUR_API_KEY",
).associateWith { localProperties.getProperty(it, "").trim() }.filterValues(String::isNotEmpty)
abstract class GenerateDemoRecommendationSettings : DefaultTask() {
    @get:Input abstract val settings: MapProperty<String, String>

    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val properties = Properties().apply { putAll(settings.get()) }
        val output = outputDirectory.get().file("recommendation.properties").asFile
        output.parentFile.mkdirs()
        output.outputStream().use { properties.store(it, "Time-limited demo settings") }
    }
}
val generateDemoRecommendationSettings = tasks.register<GenerateDemoRecommendationSettings>(
    "generateDemoRecommendationSettings",
) {
    settings.set(demoRecommendationSettings)
    outputDirectory.set(layout.buildDirectory.dir("generated/demoRecommendationAssets"))
}

android {
    namespace = "dev.klyves.pleos.gildongi"
    testBuildType = providers.gradleProperty("testBuildType").orElse("debug").get()
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.klyves.pleos.gildongi"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", JsonOutput.toJson(kakaoNativeAppKey))
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                fun requiredProperty(name: String): String = requireNotNull(
                    signingProperties.getProperty(name)?.takeIf(String::isNotBlank),
                ) {
                    "Missing $name in workspace keystore/keystore.properties."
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
        create("diagnostics") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".diagnostics"
            versionNameSuffix = "-diagnostics"
            matchingFallbacks += "debug"
        }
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
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":pleos:designsystem"))
    implementation(project(":pleos:gleo"))
    implementation(project(":pleos:a2ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.androidx.compose.material3)
    implementation(project(":pleos:vehicle"))
    implementation(project(":pleos:tts"))
    implementation(project(":pleos:location"))
    implementation(project(":pleos:kakaonavi"))
    implementation("com.kakaomobility.knsdk:knsdk:1.12.8-hotfix05") {
        exclude(group = "androidx.test.ext", module = "junit-ktx")
    }
    implementation(libs.timber)
    implementation("com.squareup.okhttp3:okhttp:3.14.9")
    implementation("io.coil-kt.coil3:coil-compose:3.6.3")
    implementation(libs.google.oss.licenses)
    "diagnosticsImplementation"(libs.leakcanary)
    "diagnosticsImplementation"(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

// Keep the responsibility boundaries visible in both the source tree and its imports.
val packageSources = fileTree("src/main/java/dev/klyves/pleos/gildongi") {
    include("**/*.kt")
}
val verifyPackageBoundaries = tasks.register("verifyPackageBoundaries") {
    group = "verification"
    description = "Check source-package paths and dependencies between app responsibilities."
    inputs.files(packageSources)
    doLast {
        val prefix = "dev.klyves.pleos.gildongi"
        val sourceRoot = file("src/main/java/dev/klyves/pleos/gildongi")
        val forbidden = mapOf(
            "input" to listOf("app", "a2ui", "ui", "data", "output"),
            "context" to listOf("app", "input", "agent", "a2ui", "output", "ui", "data"),
            "agent" to listOf("app", "input", "a2ui", "output", "ui", "data"),
            "a2ui" to
                listOf(
                    "app",
                    "input",
                    "context",
                    "data",
                    "ui.home",
                    "ui.recommendation",
                    "ui.composition",
                    "ui.navigation",
                ),
            "output" to listOf("app", "input", "a2ui", "ui", "data"),
            "data" to listOf(
                "app", "input", "a2ui", "output", "ui", "agent.travel", "agent.commute",
                "agent.policy", "agent.runtime", "agent.routing",
            ),
            "ui" to listOf("app", "data"),
            "app.recommendation" to listOf(
                "data",
                "ui.home",
                "ui.recommendation",
                "ui.composition",
            ),
            "output.recommendation" to listOf(
                "agent.runtime",
                "agent.routing",
                "agent.travel",
                "agent.commute",
            ),
        )
        val violations = mutableListOf<String>()
        packageSources.forEach { source ->
            val relative = source.relativeTo(sourceRoot).invariantSeparatorsPath
            val directory = source.parentFile.relativeTo(sourceRoot).invariantSeparatorsPath
            val expected =
                prefix + if (directory.isEmpty()) "" else "." + directory.replace('/', '.')
            val lines = source.readLines()
            if (lines.firstOrNull { it.startsWith("package ") } != "package $expected") {
                violations += "$relative: package must match its directory ($expected)"
            }
            val sourcePackage = directory.replace('/', '.')
            val excluded = forbidden.filterKeys {
                sourcePackage == it || sourcePackage.startsWith("$it.")
            }.values.flatten()
            lines.forEachIndexed { index, line ->
                if (excluded.any { line.startsWith("import $prefix.$it.") }) {
                    violations += "$relative:${index + 1}: forbidden dependency: $line"
                }
            }
        }
        check(violations.isEmpty()) { violations.joinToString("\n") }
        logger.lifecycle("App package paths and responsibility boundaries are consistent.")
    }
}
tasks.named("preBuild").configure { dependsOn(verifyPackageBoundaries) }

// AGP only publishes its dependency report for non-debuggable variants. Feed the OSS
// extractor the resolved runtime coordinates for our debug submission and diagnostic APKs.
androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(
        generateDemoRecommendationSettings,
        GenerateDemoRecommendationSettings::outputDirectory,
    )
    if (variant.buildType in setOf("debug", "diagnostics")) {
        val runtimeArtifacts = variant.runtimeConfiguration.incoming.artifactView {
            componentFilter { it is ModuleComponentIdentifier }
        }.artifacts.resolvedArtifacts
        val coordinates = runtimeArtifacts.map { artifacts ->
            artifacts.mapNotNull { it.id.componentIdentifier as? ModuleComponentIdentifier }
                .map { "${it.group}:${it.module}:${it.version}" }
                .distinct().sorted()
        }
        val output = layout.buildDirectory.file(
            "generated/ossRuntime/${variant.name}/dependencies.json",
        )
        val generateDependencies = tasks.register("${variant.name}OssRuntimeDependencies") {
            inputs.property("coordinates", coordinates)
            outputs.file(output)
            doLast {
                val entries = coordinates.get().map { coordinate ->
                    val (group, name, version) = coordinate.split(':', limit = 3)
                    mapOf("group" to group, "name" to name, "version" to version)
                }
                output.get().asFile.apply {
                    parentFile.mkdirs()
                    writeText(JsonOutput.toJson(entries))
                }
            }
        }
        tasks.named<LicensesTask>("${variant.name}OssLicensesTask") {
            dependsOn(generateDependencies)
            dependenciesJson.set(output)
        }
    }
}

spdxSbom {
    onlyUseLocalLicenses.set(true)
    targets {
        create("debug") {
            configurations.set(listOf("debugRuntimeClasspath"))
        }
    }
}

// Check resolved transitive dependencies too, so the default APK stays suitable for submission.
val submissionRuntimeClasspath = configurations.matching { it.name == "debugRuntimeClasspath" }
val verifySubmissionDependencies = tasks.register("verifySubmissionDependencies") {
    group = "verification"
    description = "Reject development diagnostic tools in the submission debug runtime."
    doLast {
        val forbidden = submissionRuntimeClasspath.single().incoming.resolutionResult.allComponents
            .mapNotNull { it.id as? ModuleComponentIdentifier }
            .filter {
                it.group == "com.squareup.leakcanary" ||
                    (
                        it.group == "androidx.compose.ui" &&
                            it.module in setOf("ui-tooling", "ui-tooling-android")
                        )
            }
        check(forbidden.isEmpty()) {
            "Development diagnostic dependencies must use diagnosticsImplementation: ${forbidden.joinToString()}"
        }
        logger.lifecycle(
            "Submission debug runtime contains no LeakCanary or Compose inspection tooling.",
        )
    }
}
tasks.matching { it.name == "preDebugBuild" }.configureEach {
    dependsOn(verifySubmissionDependencies)
}

val generatedDebugNotices = layout.buildDirectory.dir("generated/res/debugOssLicensesTask/raw")
val verifySubmissionNotices = tasks.register("verifySubmissionNotices") {
    group = "verification"
    description = "Require real, readable dependency notices in the submission debug APK."
    dependsOn("debugOssLicensesTask")
    inputs.dir(generatedDebugNotices)
    doLast {
        val directory = generatedDebugNotices.get().asFile
        val text = directory.resolve("third_party_licenses").readBytes()
        val entries = directory.resolve(
            "third_party_license_metadata",
        ).readLines().filter(String::isNotBlank)
        check(entries.isNotEmpty() && entries.none { "Debug License Info" in it }) {
            "Submission debug requires actual dependency notices, not the OSS debug placeholder."
        }
        entries.forEach { entry ->
            val (offset, length) = entry.substringBefore(' ').split(':').map(String::toLong)
            check(offset >= 0 && length > 0 && offset + length <= text.size) {
                "Invalid license text range: $entry"
            }
        }
        logger.lifecycle("Submission debug includes ${entries.size} dependency license notices.")
    }
}
tasks.matching { it.name == "preDebugBuild" }.configureEach {
    dependsOn(verifySubmissionNotices)
}

tasks.register<Sync>("prepareSubmissionDebug") {
    group = "distribution"
    description = "Check and collect the submission debug APK, SPDX SBOM, and bundled font notice."
    dependsOn(
        "assembleDebug",
        "lintDebug",
        "spdxSbomForDebug",
        verifySubmissionDependencies,
        verifySubmissionNotices,
        ":spotlessCheck",
    )
    into(layout.buildDirectory.dir("outputs/submission/debug"))
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    from(layout.buildDirectory.file("spdx/debug.spdx.json"))
    from(rootProject.file("../pleos/designsystem/src/main/assets/licenses")) {
        into("licenses")
    }
    from(generatedDebugNotices) {
        into("licenses")
    }
}

// Keep unsigned development output out of the submission directory.
tasks.register("exportReleaseApk") {
    group = "distribution"
    description = "Copy the signed release APK to apk/<teamName>_gildongi_release.apk."
    dependsOn("assembleRelease")
    val teamName = providers.gradleProperty("teamName")
    val signedApk = layout.buildDirectory.file("outputs/apk/release/app-release.apk")
    doLast {
        check(hasReleaseSigning) {
            "Configure workspace keystore/keystore.properties before exporting."
        }
        val name = teamName.orNull.orEmpty()
        check(
            name.isNotBlank() &&
                name !in setOf(".", "..") &&
                name.none {
                    it == '/' || it == '\\'
                },
        ) {
            "Specify a team name without path separators: -PteamName=<teamName>"
        }
        check(signedApk.get().asFile.isFile) { "Signed release APK was not generated." }
        copy {
            from(signedApk)
            into(rootProject.file("../apk"))
            rename { "${name}_gildongi_release.apk" }
        }
    }
}
