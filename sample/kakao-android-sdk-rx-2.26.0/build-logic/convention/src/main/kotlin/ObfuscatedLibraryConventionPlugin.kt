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

import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.HasUnitTestBuilder
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

// 난독화된 라이브러리용 플러그인. 기본 라이브러리용 플러그인에 난독화 설정만 추가
class ObfuscatedLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("kakao.sdk.library")

        extensions.configure<LibraryExtension> {
            val defaultProguardFile = getDefaultProguardFile("proguard-android-optimize.txt")

            buildTypes.getByName("release").apply {
                isMinifyEnabled = true
                proguardFiles(defaultProguardFile)
                proguardFile("proguard-rules.pro")
            }
        }

        // 난독화된 클래스를 참조할 수 없어서 Release 유닛테스트 비활성화
        extensions.configure<LibraryAndroidComponentsExtension> {
            beforeVariants(selector().withBuildType("release")) { variantBuilder ->
                (variantBuilder as? HasUnitTestBuilder)?.enableUnitTest = false
            }
        }
    }
}
