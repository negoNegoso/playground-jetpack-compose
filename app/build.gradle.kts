import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.security.MessageDigest

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":engine"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.coroutines.swing)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
    @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
    testImplementation(compose.uiTest)
}

tasks.test {
    useJUnitPlatform()
}

/**
 * Senha do professor para desligar o modo prova: ./gradlew ... -PteacherPassword=segredo
 * Só o hash vai para dentro do app. Sem a propriedade, desligar não pede senha.
 */
val generateExamConfig by tasks.registering {
    val password = providers.gradleProperty("teacherPassword").orElse("")
    val outputDir = layout.buildDirectory.dir("generated/exam-resources")
    inputs.property("teacherPassword", password)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("exam.properties").asFile
        file.parentFile.mkdirs()
        val secret = password.get()
        val hash = if (secret.isEmpty()) "" else
            MessageDigest.getInstance("SHA-256")
                .digest("compose-playground:prova:$secret".toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        file.writeText("teacherPasswordHash=$hash\n")
    }
}

sourceSets.main {
    resources.srcDir(generateExamConfig)
}

compose.desktop {
    application {
        mainClass = "dev.playground.app.MainKt"
        System.getProperty("playground.workspace")?.let { jvmArgs += "-Dplayground.workspace=$it" }
        // Roda e empacota com o JDK 21 do toolchain, mesmo que o Gradle rode em outro JDK.
        javaHome = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }
            .get().metadata.installationPath.asFile.absolutePath

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Dmg)
            packageName = "ComposePlayground"
            packageVersion = "0.1.0"
            // O compilador embutido lê as classes do JDK via jrt.
            modules("java.compiler", "java.instrument", "jdk.unsupported", "jdk.zipfs")
        }
    }
}
