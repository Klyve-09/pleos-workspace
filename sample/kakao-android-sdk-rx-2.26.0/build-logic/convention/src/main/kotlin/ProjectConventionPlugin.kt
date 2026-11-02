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
import buildlogic.support.configureSdkPom
import buildlogic.support.configureSdkPublicationRepositories
import buildlogic.support.readOpenModuleNames
import buildlogic.support.readPartnerModuleNames
import buildlogic.support.readSdkModuleNames
import buildlogic.support.sdkVersion
import buildlogic.tasks.RewriteSampleDependenciesTask
import buildlogic.tasks.SyncSdkTestDataTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Zip
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.jetbrains.dokka.gradle.DokkaCollectorTask

// 프로젝트 루트에 적용하는 플러그인. 주로 SDK 배포 및 문서화와 관련된 작업 담당.
class ProjectConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("kakao.sdk.dokka")
        pluginManager.apply("maven-publish")

        // open 디렉토리가 존재하지 않거나, 존재하더라도 디렉토리가 아닌 경우 오픈 SDK로 처리
        val isOpenSdk: Boolean = with(file("open")) { !exists() || !isDirectory }

        val projectBundleArtifactName = if (isOpenSdk) {
            "kakao-android-sdk-rx"
        } else {
            "kakao-partner-android-sdk-rx"
        }
        val docsArtifactName = "${projectBundleArtifactName}-doc"
        val docsModuleName =
            if (isOpenSdk) "kakao-open-android-docs" else "kakao-partner-android-docs"
        val testDataDir = if (isOpenSdk) "kakao-sdk-test-data" else "open/kakao-sdk-test-data"

        val projectBundleSourceDir = layout.buildDirectory.dir("project-bundle")
        val docsOutputDir = layout.buildDirectory.dir("reference-docs")

        val prepareProjectBundle = tasks.register<Sync>("prepareProjectBundle") {
            val sdkModules = readSdkModuleNames()

            into(projectBundleSourceDir)
            from(rootDir)

            exclude(
                "**/.idea",
                "**/.q327",
                "**/.scan",
                "**/.gradle/**",
                "**/build/**",
                "**/jacoco.exec",
                "**/*.iml",
                "**/kakao-sdk-test-data/**",
                "**/.git",
                "*.keystore",
                "**/README.md",
                "**/.kode",
                "**/.github",
            )

            // 샘플 프로젝트에서 sdk 모듈 제외
            rootProject.subprojects
                .filter { subproject -> subproject.name in sdkModules }
                .forEach { subproject -> exclude(subproject.projectDir.toRelativeString(rootDir)) }
        }

        val rewriteSampleDependencies = tasks.register<RewriteSampleDependenciesTask>(
            "rewriteSampleDependencies"
        ) {
            dependsOn(prepareProjectBundle)

            bundleDir.set(projectBundleSourceDir)
        }

        val packageProjectBundle = tasks.register<Zip>("packageProjectBundle") {
            group = "distribution"
            description = "Packages the sample-only source bundle."

            dependsOn(rewriteSampleDependencies)

            from(projectBundleSourceDir)
            destinationDirectory.set(layout.buildDirectory)
            archiveBaseName.set(projectBundleArtifactName)
            archiveVersion.set(sdkVersion)
        }

        val dokkaHtmlCollector = tasks.named<DokkaCollectorTask>("dokkaHtmlCollector") {
            outputDirectory.set(docsOutputDir.get().asFile)
            moduleName.set(docsModuleName)
        }

        val packageReferenceDocs = tasks.register<Zip>("packageReferenceDocs") {
            group = "documentation"
            description = "Packages the reference documentation."

            dependsOn(dokkaHtmlCollector)
            from(docsOutputDir)
            destinationDirectory.set(layout.buildDirectory)
            archiveBaseName.set(docsArtifactName)
            archiveVersion.set(sdkVersion)

            doLast { delete(docsOutputDir) }
        }

        tasks.register("publishSdk") {
            group = "publishing"

            val publishable = if (isOpenSdk) readOpenModuleNames() else readPartnerModuleNames()

            // 각 모듈의 publish 태스크에 의존성을 추가하여, publishSdk 실행 시 모든 모듈이 배포되도록 설정
            rootProject.subprojects
                .filter { project -> project.name in publishable }
                .map { project -> project.tasks.findByName("publish") }
                .forEach(::dependsOn)

            // 프로젝트 압축파일 배포
            tasks.findByName("publishProjectPublicationToMavenRepository")?.let {
                dependsOn(it)
            }
        }

        tasks.register<SyncSdkTestDataTask>("syncSdkTestData") {
            destinationDir.set(layout.projectDirectory.dir(testDataDir))
            repositoryUrl.set("git@github.daumkakao.com:kops/kakao-sdk-test-data.git")
        }

        extensions.configure<PublishingExtension> {
            repositories {
                configureSdkPublicationRepositories(this)
            }

            publications {
                register<MavenPublication>("project") {
                    groupId = SDK_GROUP_ID
                    artifactId = projectBundleArtifactName
                    version = sdkVersion
                    artifact(packageProjectBundle)
                    pom {
                        configureSdkPom(this)
                    }
                }
                register<MavenPublication>("referenceDocs") {
                    groupId = SDK_GROUP_ID
                    artifactId = docsArtifactName
                    version = sdkVersion
                    artifact(packageReferenceDocs)
                    pom {
                        configureSdkPom(this)
                    }
                }
            }
        }
    }
}
