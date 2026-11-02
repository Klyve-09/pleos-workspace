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

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import javax.inject.Inject

@DisableCachingByDefault(because = "The task performs git network operations against a mutable repository.")
abstract class SyncSdkTestDataTask @Inject constructor(
    private val execOperations: ExecOperations,
) : DefaultTask() {
    @get:Internal
    abstract val destinationDir: DirectoryProperty

    @get:Input
    abstract val repositoryUrl: Property<String>

    init {
        group = "verification"
        description = "Synchronizes the SDK test data from the remote Git repository."
        outputs.upToDateWhen { false } // 테스트 데이터를 항상 업데이트하기 위해 설정
    }

    @TaskAction
    fun sync() {
        val destination = destinationDir.get().asFile

        if (destination.resolve(".git").exists()) {
            execOperations.exec {
                workingDir = destination
                commandLine("git", "fetch", "origin")
            }
            execOperations.exec {
                workingDir = destination
                commandLine("git", "pull", "origin", "master")
            }
            return
        }

        destination.parentFile.mkdirs()
        execOperations.exec {
            workingDir = destination.parentFile
            commandLine("git", "clone", repositoryUrl.get(), destination.name)
        }
    }
}
