pluginManagement {
    repositories {
        maven { url = uri("local-m2") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        maven { url = uri("local-m2") }
        google()
        mavenCentral()
    }
}
rootProject.name = "MiaoWuFMPlayer"
include(":app")
