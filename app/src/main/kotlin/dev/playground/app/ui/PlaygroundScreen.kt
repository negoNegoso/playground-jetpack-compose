package dev.playground.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.playground.app.exam.PasteGuard
import dev.playground.app.exam.ProvideGuardedClipboard
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.designsystem.components.CodeEditor
import dev.playground.app.ui.components.DiagnosticsPanel
import dev.playground.app.ui.components.EditorTabsBar
import dev.playground.designsystem.components.FileTreeActions
import dev.playground.designsystem.components.FileTreePanel
import dev.playground.app.ui.components.GraphicsLayerPreviewCapture
import dev.playground.app.ui.components.PreviewPane
import dev.playground.app.ui.components.StatusBar
import dev.playground.app.ui.components.TopBar
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.AcademicTheme

/** Eventos da tela, agrupados para não passar uma dúzia de lambdas soltos. */
interface PlaygroundActions : FileTreeActions {
    fun onExampleSelected(example: Example)
    fun onTabSelected(path: String)
    fun onTabClosed(path: String)
    fun onEditorChange(value: TextFieldValue)
    fun onDiagnosticClick(item: DiagnosticItem)
    fun onPreviewCrashed(error: Throwable)
    fun onExport(target: ExportTarget)
    fun onPasteBlocked()
}

/**
 * Tela principal: sem estado próprio, só desenha [state] e repassa eventos.
 * Três cards lado a lado (arquivos, editor, preview) sobre o fundo neutro.
 */
@Composable
fun PlaygroundScreen(
    state: PlaygroundUiState,
    examples: List<Example>,
    pasteGuard: PasteGuard,
    actions: PlaygroundActions,
    /** Área à direita do rodapé (ex.: status da aula). */
    statusBarTrailing: @Composable RowScope.() -> Unit = {},
    /** Faixa acima dos painéis (ex.: aviso do professor). */
    banner: @Composable () -> Unit = {},
    /** Foto do preview para o professor (só usada com "Professor acompanhando"). */
    previewCapture: GraphicsLayerPreviewCapture? = null,
) {
    val spacing = AcademicTheme.spacing
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            TopBar(
                activeProject = state.activeProject,
                activeFile = state.activeTab,
                examples = examples,
                onExampleSelected = actions::onExampleSelected,
                onExport = actions::onExport,
            )
            banner()
            Row(
                Modifier.weight(1f).padding(spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
            ) {
                PanelCard(Modifier.width(260.dp).fillMaxHeight()) {
                    FileTreePanel(state.tree, state.selectedPath, actions)
                }
                PanelCard(Modifier.weight(1f).fillMaxHeight()) {
                    ProvideGuardedClipboard(pasteGuard, actions::onPasteBlocked) {
                        EditorColumn(state, actions)
                    }
                }
                PanelCard(Modifier.weight(1f).fillMaxHeight()) {
                    PreviewPane(
                        preview = state.compilation.preview,
                        isCompiling = state.compilation.isCompiling,
                        onPreviewCrashed = actions::onPreviewCrashed,
                        capture = previewCapture,
                    )
                }
            }
            StatusBar(
                state.compilation.isCompiling,
                state.compilation.lastCompileMillis,
                state.notice,
                trailing = statusBarTrailing,
            )
        }
    }
}

@Composable
private fun EditorColumn(state: PlaygroundUiState, actions: PlaygroundActions) {
    Column(Modifier.fillMaxHeight()) {
        EditorTabsBar(state.tabs, state.activeTab, actions::onTabSelected, actions::onTabClosed)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val value = state.editorValue
            if (value != null) {
                // Cada aba tem seu próprio scroll e foco.
                key(state.activeTab) { CodeEditor(value, actions::onEditorChange, state.navigation) }
            } else {
                Text(
                    "Selecione um arquivo na árvore ao lado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AcademicTheme.colors.textMuted,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        HorizontalDivider(color = AcademicTheme.colors.cardBorder)
        DiagnosticsPanel(
            state.compilation.diagnostics,
            actions::onDiagnosticClick,
            Modifier.fillMaxWidth().height(160.dp),
        )
    }
}
