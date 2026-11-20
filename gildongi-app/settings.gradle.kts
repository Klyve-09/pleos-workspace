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
include(":pleos:vehicle")
include(":pleos:tts")
include(":pleos:location")
include(":pleos:kakaonavi")
