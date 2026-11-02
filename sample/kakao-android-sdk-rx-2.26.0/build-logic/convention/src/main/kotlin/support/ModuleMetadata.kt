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
import java.util.Properties

fun Project.readOpenModuleNames(): List<String> {
    return readModuleNames("OPEN_MODULES")
}

fun Project.readPartnerModuleNames(): List<String> {
    return readModuleNames("PARTNER_MODULES")
}

fun Project.readSdkModuleNames(): List<String> {
    return readModuleNames("OPEN_MODULES", "PARTNER_MODULES")
}

fun Project.readSampleModuleNames(): List<String> {
    return readModuleNames("OPEN_SAMPLES", "PARTNER_SAMPLES")
}

private fun Project.readModuleNames(vararg keys: String): List<String> {
    val propertyFile = rootProject.file("modules.properties")
    if (!propertyFile.exists()) {
        throw IllegalStateException("modules.properties file not found in root project directory.")
    }

    val properties = Properties().apply {
        propertyFile.inputStream().use(::load)
    }

    fun read(key: String): List<String> = properties.getProperty(key)
        ?.split(",")
        ?.map(String::trim)
        ?.filter(String::isNotEmpty)
        .orEmpty()

    return keys.flatMap(::read)
}
