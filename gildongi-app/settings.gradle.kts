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
    }
}

rootProject.name = "gildongi-app"
include(":app")
include(":pleos:designsystem")
include(":pleos:gleo")
project(":pleos").projectDir = file("../pleos")
project(":pleos:designsystem").projectDir = file("../pleos/designsystem")
project(":pleos:gleo").projectDir = file("../pleos/gleo")

for (name in listOf("vehicle", "tts", "stt")) {
    include(":pleos:$name")
    project(":pleos:$name").projectDir = file("../pleos/$name")
}
