plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kover)
}

// Cobertura de testes (Kover) de todos os módulos, somada na raiz.
// Rodar: ./gradlew koverHtmlReport (relatório em build/reports/kover/html)
// ou ./gradlew koverLog (resumo no terminal).
val koverPluginId = libs.plugins.kover.get().pluginId

subprojects {
    apply(plugin = koverPluginId)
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
