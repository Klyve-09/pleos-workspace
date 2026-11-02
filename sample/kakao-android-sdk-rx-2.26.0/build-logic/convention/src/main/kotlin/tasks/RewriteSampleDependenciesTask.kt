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
package buildlogic.tasks

import buildlogic.support.SDK_GROUP_ID
import buildlogic.support.readSampleModuleNames
import buildlogic.support.readSdkModuleNames
import buildlogic.support.sdkVersion
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.nio.charset.StandardCharsets.UTF_8

@DisableCachingByDefault(because = "The task rewrites copied source files in-place.")
abstract class RewriteSampleDependenciesTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val bundleDir: DirectoryProperty

    @TaskAction
    fun rewrite() {
        val bundleRootDir = bundleDir.get().asFile
        val modulePathMap = project.readSdkModuleNames()
            .associate { moduleName ->
                ":$moduleName" to "$SDK_GROUP_ID:v2-$moduleName:${project.sdkVersion}"
            }
        val sampleBuildFiles = project.readSampleModuleNames()
            .map { moduleName ->
                "$moduleName/${BUILD_FILE_NAME}"
            }
            .sorted()

        sampleBuildFiles.forEach { relativePath ->
            val buildFile = if (bundleRootDir.resolve(relativePath).exists()) {
                bundleRootDir.resolve(relativePath)
            } else {
                bundleRootDir.resolve("open/$relativePath")
            }

            if (!buildFile.exists()) {
                logger.info("Skipping missing sample build file: ${buildFile.path}")
                return@forEach
            }
            val originalContent = buildFile.readText(UTF_8)

            // project(":moduleName") 형태를 com.kakao.sdk:v2-moduleName:version 형태로 변환
            val rewrittenContent = projectDependencyRegex.replace(originalContent) { match ->
                val projectPath = match.groupValues[1]
                modulePathMap[projectPath]?.let { "\"$it\"" } ?: match.value
            }

            if (rewrittenContent != originalContent) {
                buildFile.writeText(rewrittenContent, UTF_8)
            }
        }
    }

    companion object {
        private const val BUILD_FILE_NAME = "build.gradle.kts"

        // 샘플 build.gradle.kts 안에서 project(":moduleName") 의존성을 찾는 용도
        private val projectDependencyRegex = Regex("""project\(\s*"(:[^"]+)"\s*\)""")
    }
}
