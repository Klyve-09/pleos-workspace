pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.google.android.gms.oss-licenses-plugin") {
                useModule("com.google.android.gms:oss-licenses-plugin:${requested.version}")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://nexus-playground.pleos.ai/repository/maven-releases/") {
            content { includeGroupByRegex("ai\\.pleos\\..*") }
        }
        maven("https://devrepo.kakaomobility.com/repository/kakao-mobility-android-knsdk-public/")
    }
}

rootProject.name = "gildongi-app"
include(":app")
include(":pleos:designsystem")
include(":pleos:gleo")
include(":pleos:a2ui")
project(":pleos").projectDir = file("../pleos")
project(":pleos:designsystem").projectDir = file("../pleos/designsystem")
project(":pleos:gleo").projectDir = file("../pleos/gleo")
project(":pleos:a2ui").projectDir = file("../pleos/a2ui")

for (name in listOf("vehicle", "tts", "stt", "location", "kakaonavi")) {
    include(":pleos:$name")
    project(":pleos:$name").projectDir = file("../pleos/$name")
}
