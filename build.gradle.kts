buildscript {
    dependencies {
        // Kotlin Gradle plugin used by AGP's built-in Kotlin, instead of AGP's default.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
}
