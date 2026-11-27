plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.android") version "2.2.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}

tasks.wrapper {
    gradleVersion = "8.14.5"
    distributionType = org.gradle.api.tasks.wrapper.Wrapper.DistributionType.BIN
    validateDistributionUrl = true
}
