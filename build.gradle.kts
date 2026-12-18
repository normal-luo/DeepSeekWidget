plugins {
    // AGP 8.13.2 + Gradle 8.14.9 can build inside the restricted workspace where
    // Gradle 9's projectDir.canWrite() validation fails. AGP 9.3 requires Gradle 9.5.
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.4.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
}
