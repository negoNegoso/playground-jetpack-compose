import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":engine"))
    implementation(project(":designsystem"))
    implementation(project(":classroom"))
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":updater"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.coroutines.swing)
    // Bibliotecas disponíveis para o código do aluno (o compilador usa o classpath do app).
    implementation(libs.navigation.compose)
    // Catálogo embutido (engine/dependencies/LibraryCatalog): opcionais só entram no classpath do
    // aluno quando declaradas no build.gradle.kts do projeto.
    implementation(libs.compose.material.icons.extended)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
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
        mainClass = "dev.playground.app.MainKt"
        System.getProperty("playground.workspace")?.let { jvmArgs += "-Dplayground.workspace=$it" }
        // Roda e empacota com o JDK 21 do toolchain, mesmo que o Gradle rode em outro JDK.
        javaHome = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }
            .get().metadata.installationPath.asFile.absolutePath

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "ComposePlayground"
            packageVersion = appVersion ?: "1.0.0"
            description = "Playground offline de Jetpack Compose para aulas e provas"
            vendor = "Compose Playground"

            windows {
                // Instala na conta do aluno, sem precisar de administrador.
                perUserInstall = true
                menu = true
                menuGroup = "Compose Playground"
                shortcut = true
                upgradeUuid = "6f1d1b8e-3c2a-4a6e-9f0b-2d7c8e5a4b31"
            }
            linux {
                shortcut = true
                menuGroup = "Development"
            }
            macOS {
                bundleID = "dev.playground.compose"
            }
            // java.se: API Java SE completa, para o compilador embutido (que usa
            // java.management, java.compiler etc.) e para o código dos alunos.
            modules("java.se", "jdk.unsupported", "jdk.zipfs", "jdk.management")
        }
    }
}
