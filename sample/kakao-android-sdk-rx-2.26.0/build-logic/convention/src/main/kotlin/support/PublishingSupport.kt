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
package buildlogic.support

import org.gradle.api.Project
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.publish.maven.MavenPom

fun Project.configureSdkPublicationRepositories(repositories: RepositoryHandler) {
    val snapshotUrl = providers.gradleProperty("NEXUS_SNAPSHOT_REPOSITORY_URL")
    val releaseUrl = providers.gradleProperty("NEXUS_RELEASE_REPOSITORY_URL")
    val username = providers.gradleProperty("NEXUS_USERNAME")
    val password = providers.gradleProperty("NEXUS_PASSWORD")

    val targetUrl = if (sdkVersion.endsWith("-SNAPSHOT")) snapshotUrl else releaseUrl

    if (targetUrl.isPresent && username.isPresent && password.isPresent) {
        repositories.maven {
            url = uri(targetUrl.get())
            credentials {
                this.username = username.get()
                this.password = password.get()
            }
        }
    }
}

fun Project.configureSdkPom(pom: MavenPom) = with(pom) {
    licenses {
        license {
            name.set("The Apache Software License, Version 2.0")
            url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            distribution.set("repo")
        }
    }
}
