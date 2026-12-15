plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint) apply false
}

// Cobertura de testes (Kover) de todos os módulos, somada na raiz.
// Rodar: ./gradlew koverHtmlReport (relatório em build/reports/kover/html)
// ou ./gradlew koverLog (resumo no terminal).
val koverPluginId = libs.plugins.kover.get().pluginId

// Lint de estilo (ktlint) em todos os módulos. As regras ficam no .editorconfig.
// Rodar: ./gradlew ktlintCheck (verifica) ou ./gradlew ktlintFormat (corrige).
val ktlintPluginId = libs.plugins.ktlint.get().pluginId
val ktlintVersion = libs.versions.ktlint.cli.get()

subprojects {
    apply(plugin = koverPluginId)
    apply(plugin = ktlintPluginId)
    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set(ktlintVersion)
    }
    configure<kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension> {
        currentProject {
            // Mede só o nosso código. Instrumentar o compilador Kotlin embutido
            // (e as bibliotecas) quebra a compilação em memória do engine.
            instrumentation {
                excludedClasses.addAll(
                    "org.jetbrains.*", "com.intellij.*", "kotlin.*", "kotlinx.*",
                    "androidx.*", "org.intellij.*", "it.unimi.*", "com.google.*",
                )
            }
        }
    }
}

dependencies {
    subprojects.forEach { kover(it) }
}
