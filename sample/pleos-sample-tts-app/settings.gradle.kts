pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://nexus-playground.pleos.ai/repository/maven-releases/")
    }
}

rootProject.name = "PleosTtsSampleApp"
include(":app")

include(":pleos:tts")
project(":pleos").projectDir = file("../../pleos")
project(":pleos:tts").projectDir = file("../../pleos/tts")
