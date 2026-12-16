package dev.playground.app.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.designsystem.components.EditorNavigation
import dev.playground.designsystem.components.LibraryRowUiState
import dev.playground.designsystem.components.TreeRow
import dev.playground.engine.Diagnostic

/** Estado da tela do playground do aluno, imutável e emitido pelo [PlaygroundViewModel]. */
@Immutable
data class PlaygroundUiState(
    val tree: List<TreeRow> = emptyList(),
    val selectedPath: String? = null,
    val tabs: List<String> = emptyList(),
    val activeTab: String? = null,
    /** Conteúdo + cursor do arquivo ativo; null quando nenhum arquivo está aberto. */
    val editorValue: TextFieldValue? = null,
    /** O arquivo ativo abre só para leitura (respostas da prova ou prova encerrada). */
    val editorReadOnly: Boolean = false,
    val navigation: EditorNavigation? = null,
    /** Nome do projeto em preview (pasta de primeiro nível), ou null para a raiz. */
    val activeProject: String? = null,
    val compilation: CompilationUiState = CompilationUiState(),
    /** Mensagem curta para o aluno (ex.: cola bloqueada, arquivo exportado). */
    val notice: String? = null,
    /** Tela Bibliotecas aberta para o projeto ativo; null quando fechada. */
    val libraries: LibrariesUiState? = null,
)

/** Tela Bibliotecas: catálogo embutido com o estado de cada biblioteca no projeto [project] (null = raiz). */
@Immutable
data class LibrariesUiState(val project: String?, val rows: List<LibraryRowUiState>)

/** Resultado da última compilação: preview, problemas e tempo. */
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

/** O que o painel de preview mostra. */
sealed interface PreviewState {
    /** Nada compilado ainda. */
    data object Idle : PreviewState

    /** [version] muda a cada compilação para forçar um preview novo (estado zerado). */
    data class Ready(val version: Int, val content: @Composable () -> Unit) : PreviewState

    /** O código do aluno tem [errorCount] erros de compilação. */
    data class CompileError(val errorCount: Int) : PreviewState

    /** O projeto compila, mas não declara `@Composable fun App()`. */
    data object MissingEntry : PreviewState

    /** O preview lançou exceção ao rodar; o editor continua funcionando. */
    data class RuntimeError(val message: String) : PreviewState
}
