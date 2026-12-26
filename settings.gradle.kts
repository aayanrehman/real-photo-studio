pluginManagement {
    repositories {
        google()
        // The copy by Google first. Maven Central sometimes refuses the computers of GitHub ("too many requests").
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // The copy by Google first. Maven Central sometimes refuses the computers of GitHub ("too many requests").
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        // Only for the C2PA library of the Content Authenticity Initiative.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.contentauth") }
        }
    }
}

rootProject.name = "real-photo-studio"
include(":app")
