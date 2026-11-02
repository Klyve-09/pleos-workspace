pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    versionCatalogs {
        create("sampleLibs") {
            from(files("gradle/sample.libs.versions.toml"))
        }
    }

    repositories {
        google()
        mavenCentral()
        maven {
            url = java.net.URI("https://devrepo.kakao.com/nexus/content/groups/public/")
        }
    }
}

val opens: List<String>
    get() = with(java.util.Properties()) {
        val fileName = "modules.properties"
        val file = if (File(fileName).exists()) File(fileName) else File("../$fileName")
        file.inputStream().use { load(it) }

        fun readModules(key: String): List<String> = getProperty(key)
            .split(",")
            .map(String::trim)
            .filter(String::isNotEmpty)

        val modules = readModules("OPEN_MODULES")
        val samples = readModules("OPEN_SAMPLES")
        modules + samples
    }

opens.forEach {
    include(":$it")
    project(":$it").projectDir = File(it)
}