buildscript {
    dependencies {
        // AGP 9 includes Kotlin. This line sets the Kotlin version to match the Compose plugin.
        classpath(libs.kotlin.gradle)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.roborazzi) apply false
}
