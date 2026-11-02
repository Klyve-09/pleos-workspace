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

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.jetbrains.dokka.gradle.DokkaTask

// Dokka 플러그인 적용과 공통 설정을 담당하는 플러그인.
class DokkaConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.dokka")

        tasks.withType(DokkaTask::class.java).configureEach {
            moduleName.set(project.name)
            dokkaSourceSets.configureEach {
                val packagesFile = project.rootProject.projectDir.resolve("packages.md")
                if (packagesFile.exists()) {
                    includes.from(packagesFile)
                }
                skipEmptyPackages.set(true)
                noJdkLink.set(true)
                noStdlibLink.set(true)
                noAndroidSdkLink.set(true)

                listOf(
                    "androidx",
                    "dagger",
                    "io.reactivex",
                        "com.google",
                    ).forEach { prefix ->
                        perPackageOption {
                            matchingRegex.set("${prefix}($|\\.).*")
                        suppress.set(true)
                    }
                }
            }
        }
    }
}
