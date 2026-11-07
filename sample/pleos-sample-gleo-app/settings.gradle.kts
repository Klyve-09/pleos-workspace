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
    }
}
rootProject.name = "pleos-sample-gleo-app"
include(":app")
include(":pleos:gleo")
project(":pleos:gleo").projectDir = file("../../pleos/gleo")
