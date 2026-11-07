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
include(":app", ":pleos:designsystem", ":pleos:a2ui")
project(":pleos").projectDir = file("../../pleos")
project(":pleos:designsystem").projectDir = file("../../pleos/designsystem")
project(":pleos:a2ui").projectDir = file("../../pleos/a2ui")
