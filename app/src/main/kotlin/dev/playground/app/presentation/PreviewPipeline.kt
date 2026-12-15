package dev.playground.app.presentation

import dev.playground.app.preview.PreviewEntryPoint
import dev.playground.app.preview.PreviewLoader
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.engine.CompilationResult
import dev.playground.engine.Severity
import dev.playground.engine.SourceCompiler
import dev.playground.engine.SourceFile

/** O que compilar: os arquivos .kt de um projeto (caminhos relativos ao projeto). */
data class CompileRequest(val project: String?, val sources: Map<String, String>)

/** Compila um projeto e transforma o resultado em estado de preview. */
class PreviewPipeline(
    private val compiler: SourceCompiler,
    private val previewLoader: PreviewLoader,
) {
    private var previewVersion = 0

    /**
     * Compila [request] junto com o ponto de entrada gerado e carrega o preview.
     * Problemas do código gerado ficam de fora; erro do aluno vira estado, nunca exceção.
     */
    suspend fun run(request: CompileRequest): CompilationUiState {
        val sources = request.sources.map { (name, content) -> SourceFile(name, content) } + PreviewEntryPoint.source()
        val result = compiler.compile(sources)
        val userDiagnostics = result.diagnostics.filterNot { PreviewEntryPoint.isGenerated(it.file) }
        val userErrors = userDiagnostics.count { it.severity == Severity.ERROR }

        val preview = when (result) {
            is CompilationResult.Failure ->
                if (userErrors == 0) PreviewState.MissingEntry else PreviewState.CompileError(userErrors)
            is CompilationResult.Success -> previewLoader.load(result.outputDir).fold(
                onSuccess = { PreviewState.Ready(++previewVersion, it) },
                onFailure = { PreviewState.RuntimeError(it.describe()) },
            )
        }
        return CompilationUiState(
            preview = preview,
            diagnostics = userDiagnostics.map { DiagnosticItem(it, it.file?.let { file -> WorkspacePaths.join(request.project, file) }) },
            isCompiling = false,
            lastCompileMillis = result.durationMillis,
        )
    }
}

internal fun Throwable.describe(): String {
    val root = generateSequence(this) { it.cause }.last()
    return "${root::class.simpleName}: ${root.message.orEmpty()}"
}
