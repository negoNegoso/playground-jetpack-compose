package dev.playground.engine

import java.nio.file.Path

/** Um arquivo-fonte Kotlin. [name] é o caminho relativo, com "/" (ex.: "telas/Home.kt"). */
data class SourceFile(val name: String, val content: String)

enum class Severity { ERROR, WARNING, INFO }

/** Mensagem do compilador, apontando para um arquivo/linha/coluna quando possível. */
data class Diagnostic(
    val severity: Severity,
    val message: String,
    val file: String? = null,
    val line: Int? = null,
    val column: Int? = null,
)

sealed interface CompilationResult {
    val diagnostics: List<Diagnostic>
    val durationMillis: Long

    /** Compilação OK. [outputDir] contém os .class gerados. */
    data class Success(
        val outputDir: Path,
        override val diagnostics: List<Diagnostic>,
        override val durationMillis: Long,
    ) : CompilationResult

    data class Failure(
        override val diagnostics: List<Diagnostic>,
        override val durationMillis: Long,
    ) : CompilationResult
}
