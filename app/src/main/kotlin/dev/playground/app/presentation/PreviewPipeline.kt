package dev.playground.app.presentation

import dev.playground.app.preview.PreviewEntryPoint
import dev.playground.app.preview.PreviewLoader
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.engine.CompilationResult
import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity
import dev.playground.engine.SourceCompiler
import dev.playground.engine.SourceFile
import dev.playground.engine.dependencies.BuildScriptParser
import dev.playground.engine.dependencies.DependencyResolver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * O que compilar: os arquivos .kt de um projeto (caminhos relativos ao projeto) e o
 * `build.gradle.kts` da raiz dele, se houver.
 */
data class CompileRequest(val project: String?, val sources: Map<String, String>, val buildScript: String? = null) {
    companion object {
        /** Separa, entre os arquivos de um projeto, os fontes .kt e o `build.gradle.kts` da raiz. */
        fun of(project: String?, files: Map<String, String>): CompileRequest = CompileRequest(
            project = project,
            sources = files.filterKeys(WorkspacePaths::isKotlinFile),
            buildScript = files[BuildScriptParser.FILE_NAME],
        )
    }
}

/** Compila um projeto e transforma o resultado em estado de preview. */
class PreviewPipeline(
    private val compiler: SourceCompiler,
    private val previewLoader: PreviewLoader,
    /** Onde ler o `build.gradle.kts` e os imports: fora da thread da interface. */
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** Lê o `build.gradle.kts` contra o catálogo embutido (sem estado: um por pipeline basta). */
    private val resolver = DependencyResolver()

    private var previewVersion = 0

    /**
     * Resolve as bibliotecas do `build.gradle.kts`, compila [request] junto com o ponto de entrada
     * gerado e carrega o preview. Problemas do código gerado ficam de fora; erro do aluno (no código
     * ou no `build.gradle.kts`) vira estado, nunca exceção.
     */
    suspend fun run(request: CompileRequest): CompilationUiState {
        val userSources = request.sources.map { (name, content) -> SourceFile(name, content) }
        // Leitura de texto fora da thread da interface: o arquivo pode ser grande (vem até do enunciado).
        val (resolution, dependencyDiagnostics) = withContext(parseDispatcher) {
            val resolution = resolver.resolve(request.buildScript)
            resolution to resolution.diagnostics + resolver.importHints(userSources, resolution.libraries)
        }
        if (resolution.hasErrors) {
            return CompilationUiState(
                preview = PreviewState.CompileError(resolution.diagnostics.count { it.severity == Severity.ERROR }),
                diagnostics = dependencyDiagnostics.toItems(request.project),
            )
        }
        val result = compiler.compile(userSources + PreviewEntryPoint.source(), resolution.libraries)
        val userDiagnostics = dependencyDiagnostics + result.diagnostics.filterNot { PreviewEntryPoint.isGenerated(it.file) }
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
            diagnostics = userDiagnostics.toItems(request.project),
            isCompiling = false,
            lastCompileMillis = result.durationMillis,
        )
    }
}

private fun List<Diagnostic>.toItems(project: String?): List<DiagnosticItem> =
    map { DiagnosticItem(it, it.file?.let { file -> WorkspacePaths.join(project, file) }) }

internal fun Throwable.describe(): String {
    val root = generateSequence(this) { it.cause }.last()
    return "${root::class.simpleName}: ${root.message.orEmpty()}"
}
