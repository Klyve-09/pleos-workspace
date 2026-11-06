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

rootProject.name = "PleosComposeDesignSample"
include(":app", ":pleos:designsystem")
project(":pleos").projectDir = file("../../pleos")
project(":pleos:designsystem").projectDir = file("../../pleos/designsystem")
