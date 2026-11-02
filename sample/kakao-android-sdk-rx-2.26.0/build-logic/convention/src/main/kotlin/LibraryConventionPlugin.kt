/*
  Copyright 2026 Kakao Corp.

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

     http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
 */
package buildlogic

import buildlogic.support.SDK_GROUP_ID
import buildlogic.support.addCommonLibraryTestDependencies
import buildlogic.support.configureCommonJvmTests
import buildlogic.support.configureLibraryAndroid
import buildlogic.support.configureSdkPom
import buildlogic.support.configureSdkPublicationRepositories
import buildlogic.support.sdkModuleArtifactId
import buildlogic.support.sdkVersion
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.bundling.Jar
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import java.io.File
import java.util.regex.Pattern

// SDK 모듈에 적용하는 플러그인. 공통 설정과 배포 구성 적용.
class LibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        pluginManager.apply("org.jetbrains.kotlin.plugin.parcelize")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        pluginManager.apply("maven-publish")
        pluginManager.apply("kakao.sdk.dokka")

        group = SDK_GROUP_ID
        version = sdkVersion

        extensions.configure<LibraryExtension> {
            configureLibraryAndroid(this)
            buildFeatures.viewBinding = true
        }

        configureCommonJvmTests()
        addCommonLibraryTestDependencies()

        val sourcesJar = registerSourcesJarTask()

        extensions.configure<PublishingExtension> {
            repositories {
                configureSdkPublicationRepositories(this)
            }

            publications {
                register<MavenPublication>("release") {
                    groupId = SDK_GROUP_ID
                    artifactId = sdkModuleArtifactId
                    version = sdkVersion
                    artifact(sourcesJar)

                    pom {
                        configureSdkPom(this)
                    }
                }
            }
        }

        components.configureEach {
            if (name != "release") {
                return@configureEach
            }

            extensions.getByType<PublishingExtension>()
                .publications
                .named("release", MavenPublication::class.java) {
                    from(this@configureEach)
                }
        }
    }
}

private fun Project.registerSourcesJarTask() = tasks.register<Jar>("sourcesJar") {
    archiveClassifier.set("sources")
    includeEmptyDirs = false

    from(
        provider {
            val sourceDirectories = listOf(
                file("src/main/java"),
                file("src/main/kotlin"),
            ).filter(File::exists)

            if (!pluginManager.hasPlugin("kakao.sdk.library.obfuscated")) {
                return@provider sourceDirectories
            }

            val includes = listOf(
                file("proguard-rules.pro"),
                file("consumer-rules.pro"),
            )
                .filter(File::exists)
                .flatMap(::collectNonObfuscatedSources)

            if (includes.isEmpty()) {
                error(
                    "Unable to derive sourcesJar includes for obfuscated module $path; " +
                        "no supported keep rules were found."
                )
            }

            sourceDirectories.map { dir ->
                fileTree(mapOf("dir" to dir, "includes" to includes))
            }
        }
    )
}

private val keepClassPattern = Pattern.compile(
    """-keep(?:names|classmembers|classeswithmembers|classmembernames|classeswithmembernames)?\s+class\s+([\w.$*]+)\s*(?:\{.*)?"""
)

private fun collectNonObfuscatedSources(file: File): List<String> {
    val includes = mutableListOf<String>()
    var lineNumber = 0

    file.forEachLine { line ->
        lineNumber += 1
        val trimmed = line.trim()

        if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.startsWith("-keep")) {
            return@forEachLine
        }

        val matcher = keepClassPattern.matcher(trimmed)
        if (!matcher.matches()) {
            error("Unsupported keep rule in ${file.path}:$lineNumber -> $trimmed")
        }

        includes += expandKeepClassPattern(matcher.group(1))
    }

    return includes.distinct()
}

private fun expandKeepClassPattern(className: String): List<String> {
    return when {
        !className.contains("*") -> listOf(
            className.replace('.', '/') + ".java",
            className.replace('.', '/') + ".kt",
        )

        className.endsWith(".*") -> {
            val packagePath = className.removeSuffix(".*").replace('.', '/')
            listOf(
                "$packagePath/**/*.java",
                "$packagePath/**/*.kt",
            )
        }

        className.contains(".*") -> {
            val path = buildString {
                className.split('.').forEach { part ->
                    if (part == "*") {
                        append("**/")
                    } else {
                        append(part)
                        append("/")
                    }
                }
            }
            listOf(
                "${path}*.java",
                "${path}*.kt",
            )
        }

        else -> error("Unsupported wildcard pattern in keep rule class name: $className")
    }
}
