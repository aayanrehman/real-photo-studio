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
        // Only for the C2PA library of the Content Authenticity Initiative.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.contentauth") }
        }
    }
}

rootProject.name = "real-photo-studio"
include(":app")
