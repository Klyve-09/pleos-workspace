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

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import java.io.File

fun Project.configureLibraryAndroid(extension: LibraryExtension) = with(extension) {
    compileSdk = libs.intVersion("compileSdk")

    defaultConfig.apply {
        minSdk = libs.intVersion("minSdk")
        lint.targetSdk = libs.intVersion("targetSdk")
        testOptions.targetSdk = libs.intVersion("targetSdk")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes.apply {
        getByName("debug").isMinifyEnabled = false
        getByName("release").isMinifyEnabled = false
    }

    compileOptions.apply {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    publishing.singleVariant("release")
    testOptions.unitTests.isIncludeAndroidResources = true

    val testDataDirs = listOf(
        rootProject.projectDir.resolve("kakao-sdk-test-data"),
        rootProject.projectDir.resolve("open/kakao-sdk-test-data"),
    ).distinct().filter(File::exists)

    if (testDataDirs.isNotEmpty()) {
        sourceSets.named("test") {
            resources.srcDirs(testDataDirs)
        }
        sourceSets.named("androidTest") {
            resources.srcDirs(testDataDirs)
        }
    }
}

fun Project.configureApplicationAndroid(extension: ApplicationExtension) = with(extension) {
    compileSdk = libs.intVersion("compileSdk")

    defaultConfig.apply {
        minSdk = libs.intVersion("minSdk")
        targetSdk = libs.intVersion("targetSdk")
        versionCode = libs.intVersion("versionCode")
        versionName = sdkVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true
    }

    compileOptions.apply {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions.unitTests.isIncludeAndroidResources = true
    buildFeatures.viewBinding = true
}

fun Project.configureSampleApplicationAndroid(extension: ApplicationExtension) = with(extension) {
    configureApplicationAndroid(this)

    buildTypes.getByName("release").apply {
        isMinifyEnabled = true
        proguardFiles(
            getDefaultProguardFile("proguard-android-optimize.txt"),
            "proguard-rules.pro",
        )
    }

    configureSampleReleaseSigning(this)
}

fun Project.configureSampleSharedAndroid(extension: LibraryExtension): Unit = with(extension) {
    configureLibraryAndroid(this)

    defaultConfig.apply {
        consumerProguardFiles("consumer-rules.pro")
    }

    lint.targetSdk = libs.intVersion("targetSdk")
    testOptions.targetSdk = libs.intVersion("targetSdk")

    buildTypes.getByName("release").apply {
        proguardFiles(
            getDefaultProguardFile("proguard-android-optimize.txt"),
            "proguard-rules.pro",
        )
    }
}

private fun Project.configureSampleReleaseSigning(
    extension: ApplicationExtension,
) = with(extension) {
    val keystoreFileName = providers.gradleProperty("kakao.keystorefilename").orNull ?: return
    val keyAlias = providers.gradleProperty("kakao.keyalias").orNull
    val keyPassword = providers.gradleProperty("kakao.keypassword").orNull
    val storePassword = providers.gradleProperty("kakao.storepassword").orNull

    signingConfigs.create("release").apply {
        storeFile = file("${rootProject.projectDir}/$keystoreFileName")
        this.keyAlias = keyAlias
        this.keyPassword = keyPassword
        this.storePassword = storePassword
    }

    buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
}

fun Project.configureCommonJvmTests() {
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        systemProperty("robolectric.enabledSdks", "35")

        // 로보레틱이 의존성 다운로드 시 프록시 설정이 필요한 경우 환경변수로 전달
        System.getenv("ROBOLECTRIC_PROXY_HOST")?.let { host ->
            systemProperty("robolectric.dependency.proxy.host", host)
        }
        System.getenv("ROBOLECTRIC_PROXY_PORT")?.let { port ->
            systemProperty("robolectric.dependency.proxy.port", port)
        }
    }
}

fun Project.addCommonLibraryTestDependencies() {
    fun bundle(alias: String) = libs.findBundle(alias).get().get()

    dependencies {
        bundle("sdk-test").forEach { dependency ->
            add("testImplementation", dependency)
        }
        bundle("sdk-test-runtime").forEach { dependency ->
            add("testRuntimeOnly", dependency)
        }
        bundle("sdk-android-test").forEach { dependency ->
            add("androidTestImplementation", dependency)
        }
    }
}
