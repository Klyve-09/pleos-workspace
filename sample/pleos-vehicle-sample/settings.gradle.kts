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
        maven { url = uri("https://nexus-playground.pleos.ai/repository/maven-releases/") }
    }
}

rootProject.name = "PleosVehicleSample"
include(":app")

include(":pleos:vehicle")
project(":pleos").projectDir = file("../../pleos")
project(":pleos:vehicle").projectDir = file("../../pleos/vehicle")
