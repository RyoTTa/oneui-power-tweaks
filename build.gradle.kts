// Top-level build file.
plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 has built-in Kotlin support. Declaring the Compose compiler plugin here
    // also aligns the Kotlin Gradle Plugin version to the same Kotlin version.
    alias(libs.plugins.kotlin.compose) apply false
}
