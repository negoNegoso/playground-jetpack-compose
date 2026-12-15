package dev.playground.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.designsystem.components.CodeEditor
import dev.playground.designsystem.components.EditorNavigation
import dev.playground.app.ui.components.DiagnosticsPanel
import dev.playground.app.ui.components.DiagnosticsStatusPill
import dev.playground.app.ui.components.PreviewStatusPill
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.WindowWidthClass
import dev.playground.app.ui.components.EditorTabsBar
import dev.playground.designsystem.components.FileTreeActions
import dev.playground.designsystem.components.FileTreePanel
import dev.playground.app.ui.components.GraphicsLayerPreviewCapture
import dev.playground.app.ui.components.PreviewPane
import dev.playground.app.ui.components.StatusBar
import dev.playground.app.ui.components.TopBar
import dev.playground.designsystem.components.CollapsiblePanel
import dev.playground.designsystem.components.CollapseEdge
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
            BoxWithConstraints(Modifier.weight(1f)) {
                WorkArea(
                    state = state,
                    widthClass = AcademicBreakpoints.widthClassOf(maxWidth),
                    pasteGuard = pasteGuard,
                    actions = actions,
                    previewCapture = previewCapture,
                )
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

/**
 * Área de trabalho: três painéis lado a lado (arquivos, editor, preview) e Problemas embaixo.
 * Cada um recolhe para uma faixa. O estado inicial depende da largura da janela.
 */
@Composable
private fun WorkArea(
    state: PlaygroundUiState,
    widthClass: WindowWidthClass,
    pasteGuard: PasteGuard,
    actions: PlaygroundActions,
    previewCapture: GraphicsLayerPreviewCapture?,
) {
    val spacing = AcademicTheme.spacing
    // Ao mudar de faixa de largura, volta ao padrão daquela faixa; dentro dela, vale a escolha do aluno.
    var layout by remember(widthClass) { mutableStateOf(PanelLayout.forWidth(widthClass)) }
    // Ida ao código já aplicada: reabrir o editor pelo botão não repete a última ida a uma linha.
    var appliedNavigationId by remember { mutableStateOf(state.navigation?.id) }
    fun toggle(panel: StudioPanel) {
        if (panel == StudioPanel.EDITOR) appliedNavigationId = state.navigation?.id
        layout = layout.toggle(panel)
    }
    // Clicar num erro ou num arquivo mostra o editor no mesmo clique, antes da navegação chegar.
    // Chave inclui widthClass: o estado de layout é recriado ao mudar de faixa, e o lambda precisa do novo.
    val screenActions = remember(actions, widthClass) {
        EditorRevealingActions(actions, WorkspacePaths::isWorkspaceFile) { layout = layout.open(StudioPanel.EDITOR) }
    }
    val navigation = state.navigation?.takeIf { it.id != appliedNavigationId }
    // Só Arquivos aberto em cima: ele ocupa a largura, em vez de deixar um vazio ao lado.
    val filesFillRow = layout.files && !layout.editor && !layout.preview

    Column(Modifier.fillMaxSize().padding(spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.gutter)) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
        ) {
            CollapsiblePanel(
                title = "Arquivos",
                expanded = layout.files,
                onToggle = { toggle(StudioPanel.FILES) },
                modifier = when {
                    filesFillRow -> Modifier.weight(1f).fillMaxHeight()
                    layout.files -> Modifier.width(FILES_WIDTH).fillMaxHeight()
                    else -> Modifier.width(RAIL_WIDTH).fillMaxHeight()
                },
            ) {
                FileTreePanel(state.tree, state.selectedPath, screenActions)
            }
            CollapsiblePanel(
                title = "Editor",
                expanded = layout.editor,
                onToggle = { toggle(StudioPanel.EDITOR) },
                modifier = if (layout.editor) Modifier.weight(1f).fillMaxHeight() else Modifier.width(RAIL_WIDTH).fillMaxHeight(),
            ) {
                ProvideGuardedClipboard(pasteGuard, actions::onPasteBlocked) {
                    EditorColumn(state, navigation, actions)
                }
            }
            CollapsiblePanel(
                title = "Preview",
                expanded = layout.preview,
                onToggle = { toggle(StudioPanel.PREVIEW) },
                edge = CollapseEdge.End,
                modifier = if (layout.preview) Modifier.weight(1f).fillMaxHeight() else Modifier.width(RAIL_WIDTH).fillMaxHeight(),
                trailing = { PreviewStatusPill(state.compilation.preview, state.compilation.isCompiling) },
            ) {
                PreviewPane(
                    preview = state.compilation.preview,
                    isCompiling = state.compilation.isCompiling,
                    onPreviewCrashed = actions::onPreviewCrashed,
                    capture = previewCapture,
                )
            }
        }
        CollapsiblePanel(
            title = "Problemas",
            expanded = layout.problems,
            onToggle = { toggle(StudioPanel.PROBLEMS) },
            edge = CollapseEdge.Bottom,
            modifier = Modifier.fillMaxWidth().height(if (layout.problems) PROBLEMS_HEIGHT else RAIL_HEIGHT),
            trailing = { DiagnosticsStatusPill(state.compilation.diagnostics) },
        ) {
            DiagnosticsPanel(
                state.compilation.diagnostics,
                screenActions::onDiagnosticClick,
                Modifier.fillMaxSize(),
            )
        }
    }
}

private val FILES_WIDTH = 260.dp
private val RAIL_WIDTH = 44.dp
private val RAIL_HEIGHT = 44.dp
private val PROBLEMS_HEIGHT = 160.dp

@Composable
private fun EditorColumn(state: PlaygroundUiState, navigation: EditorNavigation?, actions: PlaygroundActions) {
    Column(Modifier.fillMaxHeight()) {
        EditorTabsBar(state.tabs, state.activeTab, actions::onTabSelected, actions::onTabClosed)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val value = state.editorValue
            if (value != null) {
                // Cada aba tem seu próprio scroll e foco.
                key(state.activeTab) { CodeEditor(value, actions::onEditorChange, navigation) }
            } else {
                Text(
                    "Selecione um arquivo na árvore ao lado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AcademicTheme.colors.textMuted,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}
