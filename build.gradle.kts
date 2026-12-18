
pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        google()

        // Alternative Maven Central mirror
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2")
        }

        mavenCentral()
    }
}

rootProject.name = "CarTrack"
include(":app")
