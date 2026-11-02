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

import buildlogic.support.addCommonLibraryTestDependencies
import buildlogic.support.configureCommonJvmTests
import buildlogic.support.configureSampleSharedAndroid
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

// 샘플앱 공통 코드를 모아둔 sample-common 라이브러리 모듈용 플러그인. 필요한 공통 설정 적용.
class SampleSharedConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        pluginManager.apply("org.jetbrains.kotlin.plugin.parcelize")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")

        extensions.configure<LibraryExtension> {
            configureSampleSharedAndroid(this)
            buildFeatures.viewBinding = true
        }

        configureCommonJvmTests()
        addCommonLibraryTestDependencies()
    }
}
