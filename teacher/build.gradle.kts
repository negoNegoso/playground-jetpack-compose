import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(21)
}

// Playground Professor: acompanha os playgrounds dos alunos pela rede local.
dependencies {
    implementation(project(":designsystem"))
    implementation(project(":classroom"))
    implementation(project(":updater"))
    implementation(libs.kotlinx.coroutines.swing)

    testImplementation(kotlin("test"))
    testImplementation(testFixtures(project(":classroom")))
    @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
    testImplementation(compose.uiTest)
}

tasks.test {
    useJUnitPlatform()
}

compose.desktop {
    application {
        // Versão do instalador: -PappVersion=1.2.3 (o CI usa a tag v1.2.3). Vai também para o app
        // (-Dplayground.version) para a atualização automática saber de onde parte.
        val appVersion = providers.gradleProperty("appVersion").orNull
        appVersion?.let { jvmArgs += "-Dplayground.version=$it" }
        mainClass = "dev.playground.teacher.MainKt"
        javaHome = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }
            .get().metadata.installationPath.asFile.absolutePath

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "PlaygroundProfessor"
            packageVersion = appVersion ?: "1.0.0"
            description = "Acompanha os Compose Playgrounds dos alunos pela rede local"
            vendor = "Compose Playground"

            windows {
                perUserInstall = true
                menu = true
                menuGroup = "Compose Playground"
                shortcut = true
                upgradeUuid = "b3a4c2e1-7d5f-4e8a-9c61-0f2b8d4e6a17"
            }
            linux {
                shortcut = true
                menuGroup = "Education"
            }
            macOS {
                bundleID = "dev.playground.teacher"
            }
            modules("java.se", "jdk.unsupported", "jdk.httpserver")
        }
    }
}
