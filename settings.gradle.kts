rootProject.name = "playground-jetpack-compose"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

plugins {
    // Baixa o JDK 21 automaticamente em máquinas que não o têm.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

include(":engine", ":designsystem", ":classroom", ":updater", ":app", ":teacher")
