package dev.playground.app.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.app.workspace.TreeRow
import dev.playground.engine.Diagnostic

@Immutable
data class PlaygroundUiState(
    val tree: List<TreeRow> = emptyList(),
    val selectedPath: String? = null,
    val tabs: List<String> = emptyList(),
    val activeTab: String? = null,
    /** Conteúdo + cursor do arquivo ativo; null quando nenhum arquivo está aberto. */
    val editorValue: TextFieldValue? = null,
    val navigation: EditorNavigation? = null,
    /** Nome do projeto em preview (pasta de primeiro nível), ou null para a raiz. */
    val activeProject: String? = null,
    val compilation: CompilationUiState = CompilationUiState(),
    val isExamMode: Boolean = false,
    val examRequiresPassword: Boolean = false,
    /** Mensagem curta para o aluno (ex.: cola bloqueada, arquivo exportado). */
    val notice: String? = null,
)

@Immutable
data class CompilationUiState(
    val preview: PreviewState = PreviewState.Idle,
    val diagnostics: List<DiagnosticItem> = emptyList(),
    val isCompiling: Boolean = false,
    val lastCompileMillis: Long? = null,
)

/** Diagnóstico + caminho no workspace, para o clique levar ao arquivo certo. */
@Immutable
data class DiagnosticItem(val diagnostic: Diagnostic, val workspacePath: String?)

/** Pedido para o editor rolar e posicionar o cursor. [id] distingue pedidos repetidos. */
@Immutable
data class EditorNavigation(val path: String, val line: Int, val id: Long)

sealed interface PreviewState {
    data object Idle : PreviewState

    /** [version] muda a cada compilação para forçar um preview novo (estado zerado). */
    data class Ready(val version: Int, val content: @Composable () -> Unit) : PreviewState

    data class CompileError(val errorCount: Int) : PreviewState

    /** O projeto compila, mas não declara `@Composable fun App()`. */
    data object MissingEntry : PreviewState

    data class RuntimeError(val message: String) : PreviewState
}
