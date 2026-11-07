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

rootProject.name = "PleosSttSampleApp"
include(":app")

include(":pleos:stt")
project(":pleos").projectDir = file("../../pleos")
project(":pleos:stt").projectDir = file("../../pleos/stt")
