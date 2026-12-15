package dev.playground.engine

import java.nio.file.Path

/** Um arquivo-fonte Kotlin. [name] é o caminho relativo, com "/" (ex.: "telas/Home.kt"). */
data class SourceFile(val name: String, val content: String)

/** Gravidade de um [Diagnostic]: só [ERROR] impede gerar as classes. */
enum class Severity { ERROR, WARNING, INFO }

/** Mensagem do compilador, apontando para um arquivo/linha/coluna quando possível. */
data class Diagnostic(
    val severity: Severity,
    val message: String,
    val file: String? = null,
    val line: Int? = null,
    val column: Int? = null,
)

/** Resultado de uma compilação: [Success] com as classes ou [Failure] só com os erros. */
sealed interface CompilationResult {
    /** Erros, avisos e informações do compilador, na ordem em que saíram. */
    val diagnostics: List<Diagnostic>

    /** Tempo da compilação, mostrado ao aluno na barra de status. */
    val durationMillis: Long

    /** Compilação OK. [outputDir] contém os .class gerados. */
    data class Success(
        val outputDir: Path,
        override val diagnostics: List<Diagnostic>,
        override val durationMillis: Long,
    ) : CompilationResult

    /** Compilação com erros: nenhuma classe utilizável, só [diagnostics]. */
    data class Failure(
        override val diagnostics: List<Diagnostic>,
        override val durationMillis: Long,
    ) : CompilationResult
}
