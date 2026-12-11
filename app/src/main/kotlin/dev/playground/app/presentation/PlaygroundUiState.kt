package dev.playground.app.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import dev.playground.engine.Diagnostic

@Immutable
data class PlaygroundUiState(
    val code: String,
    val preview: PreviewState = PreviewState.Idle,
    val diagnostics: List<Diagnostic> = emptyList(),
    val isCompiling: Boolean = false,
    val lastCompileMillis: Long? = null,
)

sealed interface PreviewState {
    data object Idle : PreviewState

    /** [version] muda a cada compilação para forçar um preview novo (estado zerado). */
    data class Ready(val version: Int, val content: @Composable () -> Unit) : PreviewState

    data class CompileError(val errorCount: Int) : PreviewState

    data class RuntimeError(val message: String) : PreviewState
}
