package dev.playground.app.presentation

import dev.playground.app.preview.PreviewEntryPoint
import dev.playground.app.preview.PreviewLoader
import dev.playground.engine.CompilationResult
import dev.playground.engine.Severity
import dev.playground.engine.SourceCompiler
import dev.playground.engine.SourceFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Orquestra editor -> compilador -> preview. Não conhece UI: recebe as
 * dependências por construtor (fácil de testar e de trocar implementações).
 */
@OptIn(FlowPreview::class)
class PlaygroundViewModel(
    initialCode: String,
    private val compiler: SourceCompiler,
    private val previewLoader: PreviewLoader,
    private val scope: CoroutineScope,
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
) {
    private val _state = MutableStateFlow(PlaygroundUiState(code = initialCode))
    val state: StateFlow<PlaygroundUiState> = _state.asStateFlow()

    private var previewVersion = 0

    init {
        scope.launch {
            _state.map { it.code }
                .distinctUntilChanged()
                .debounce(debounceMillis)
                .collectLatest(::compile)
        }
    }

    fun onCodeChange(code: String) = _state.update { it.copy(code = code) }

    fun onPreviewCrashed(error: Throwable) = _state.update {
        it.copy(preview = PreviewState.RuntimeError(error.describe()))
    }

    private suspend fun compile(code: String) {
        _state.update { it.copy(isCompiling = true) }
        val result = compiler.compile(listOf(SourceFile(USER_FILE, code), PreviewEntryPoint.source()))
        val diagnostics = result.diagnostics.filterNot { PreviewEntryPoint.isGenerated(it.file) }

        val preview = when (result) {
            is CompilationResult.Failure -> PreviewState.CompileError(
                diagnostics.count { it.severity == Severity.ERROR }.coerceAtLeast(1),
            )
            is CompilationResult.Success -> previewLoader.load(result.outputDir).fold(
                onSuccess = { PreviewState.Ready(++previewVersion, it) },
                onFailure = { PreviewState.RuntimeError(it.describe()) },
            )
        }
        _state.update {
            it.copy(
                preview = preview,
                diagnostics = diagnostics,
                isCompiling = false,
                lastCompileMillis = result.durationMillis,
            )
        }
    }

    private fun Throwable.describe(): String {
        val root = generateSequence(this) { it.cause }.last()
        return "${root::class.simpleName}: ${root.message.orEmpty()}"
    }

    companion object {
        const val USER_FILE = "Main.kt"
        const val DEFAULT_DEBOUNCE_MILLIS = 700L
    }
}
