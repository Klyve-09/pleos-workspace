/*
  Copyright 2020 Kakao Corp.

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
plugins {
    id("kakao.sdk.sample.app")
}

android {
    namespace = "com.kakao.sdk.sample.rx"
    defaultConfig {
        applicationId = "com.kakao.sdk.sample.rx"
    }
}

dependencies {
    implementation(sampleLibs.androidx.appcompat)
    implementation(sampleLibs.androidx.core.ktx)
    implementation(sampleLibs.androidx.constraintlayout)
    implementation(sampleLibs.material)
    implementation(project(":sample-common"))
}
