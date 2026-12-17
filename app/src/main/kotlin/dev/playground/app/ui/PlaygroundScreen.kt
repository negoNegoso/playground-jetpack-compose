package dev.playground.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import dev.playground.app.ui.components.DiagnosticsPanel
import dev.playground.app.ui.components.DiagnosticsStatusPill
import dev.playground.app.ui.components.EditorTabsBar
import dev.playground.app.ui.components.GraphicsLayerPreviewCapture
import dev.playground.app.ui.components.LibrariesDialog
import dev.playground.app.ui.components.PreviewHeaderActions
import dev.playground.app.ui.components.PreviewPane
import dev.playground.app.ui.components.StatusBar
import dev.playground.app.ui.components.TopBar
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.CodeEditor
import dev.playground.designsystem.components.CollapseEdge
import dev.playground.designsystem.components.CollapsiblePanel
import dev.playground.designsystem.components.EditorNavigation
import dev.playground.designsystem.components.FileTreeActions
import dev.playground.designsystem.components.FileTreePanel
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelTabs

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
    fun onOpenLibraries()
    fun onCloseLibraries()
    fun onAddLibrary(id: String)
    fun onRemoveLibrary(id: String)

    /** "Salvar como imagem" na barra do Preview. */
    fun onSavePreviewImage()
}

/**
 * Tela principal: o estado do app vem em [state] e os eventos saem por [actions].
 * Só guarda o estado visual dos painéis (abertos ou recolhidos), em [StudioPanelsState].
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
    /**
     * Painel "Prova", só com prova em andamento (null sem prova). Recebe a ação que mostra o editor,
     * para "Abrir Login.kt" levar o aluno ao código em qualquer largura.
     */
    examPanel: (@Composable (showEditor: () -> Unit) -> Unit)? = null,
    /** Título do painel Prova em janela larga: "Prova", ou "Prova · LDDM" com várias provas ao mesmo tempo. */
    examPanelTitle: String = "Prova",
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints {
            val widthClass = AcademicBreakpoints.widthClassOf(maxWidth)
            val panels = remember { StudioPanelsState(widthClass, alreadyAppliedNavigationId = state.navigation?.id) }
            val examActive = examPanel != null
            // Na própria composição (idempotente): o layout novo já sai no primeiro quadro da nova largura.
            remember(widthClass, examActive) { panels.adaptTo(widthClass, examActive) }
            // Ir ao código (erro, arquivo, arquivo novo, exemplo) mostra o editor no mesmo clique.
            // Pasta x arquivo vem da árvore (fonte da verdade), não da extensão do nome.
            val tree by rememberUpdatedState(state.tree)
            val screenActions = remember(actions, panels) {
                EditorRevealingActions(
                    delegate = actions,
                    isFile = { path -> tree.firstOrNull { it.path == path }?.isFolder == false },
                    revealEditor = { panels.reveal(StudioPanel.EDITOR) },
                )
            }
            Column {
                TopBar(
                    activeProject = state.activeProject,
                    activeFile = state.activeTab,
                    examples = examples,
                    onExampleSelected = screenActions::onExampleSelected,
                    onExport = screenActions::onExport,
                    onLibraries = screenActions::onOpenLibraries,
                )
                banner()
                WorkArea(
                    state = state,
                    panels = panels,
                    compact = widthClass == WindowWidthClass.Compact,
                    pasteGuard = pasteGuard,
                    actions = screenActions,
                    previewCapture = previewCapture,
                    examPanel = examPanel,
                    examPanelTitle = examPanelTitle,
                    modifier = Modifier.weight(1f),
                )
                StatusBar(
                    state.compilation.isCompiling,
                    state.compilation.lastCompileMillis,
                    state.notice,
                    trailing = statusBarTrailing,
                )
            }
            state.libraries?.let { libraries ->
                LibrariesDialog(
                    state = libraries,
                    onAdd = screenActions::onAddLibrary,
                    onRemove = screenActions::onRemoveLibrary,
                    onDismiss = screenActions::onCloseLibraries,
                )
            }
        }
    }
}

/**
 * Área de trabalho: três painéis lado a lado (arquivos, editor, preview) e Problemas embaixo.
 * Cada um recolhe para uma faixa. O estado inicial depende da largura da janela.
 *
 * Com prova ([examPanel]), o painel Prova entra à esquerda do editor; em janela estreita ([compact]),
 * Prova, Editor e Preview viram abas e só um aparece por vez.
 */
@Composable
private fun WorkArea(
    state: PlaygroundUiState,
    panels: StudioPanelsState,
    compact: Boolean,
    pasteGuard: PasteGuard,
    actions: PlaygroundActions,
    previewCapture: GraphicsLayerPreviewCapture?,
    examPanel: (@Composable (showEditor: () -> Unit) -> Unit)?,
    examPanelTitle: String,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    val layout = panels.layout
    fun toggle(panel: StudioPanel) = panels.toggle(panel)
    val navigation = panels.pendingNavigation(state.navigation, state.activeTab)
    val showEditor = remember(panels) { { panels.reveal(StudioPanel.EDITOR) } }
    val examTabs = examPanel != null && compact
    // Só Arquivos aberto em cima: ele ocupa a largura, em vez de deixar um vazio ao lado.
    val filesFillRow = layout.files && (examTabs || (!layout.editor && !layout.preview && !(examPanel != null && layout.exam)))
    val editor = @Composable {
        ProvideGuardedClipboard(pasteGuard, actions::onPasteBlocked) {
            EditorColumn(state, navigation, panels::markApplied, actions)
        }
    }
    val preview = @Composable {
        PreviewPane(
            preview = state.compilation.preview,
            isCompiling = state.compilation.isCompiling,
            onPreviewCrashed = actions::onPreviewCrashed,
            capture = previewCapture,
        )
    }

    val previewActions = @Composable { compact: Boolean, showStatus: Boolean ->
        PreviewHeaderActions(state.compilation.preview, state.compilation.isCompiling, compact, showStatus, actions::onSavePreviewImage)
    }

    Column(modifier.fillMaxSize().padding(spacing.gutter), verticalArrangement = Arrangement.spacedBy(spacing.gutter)) {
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
                FileTreePanel(state.tree, state.selectedPath, actions)
            }
            if (examTabs) {
                if (!layout.files) {
                    TabbedPanels(layout.compactTab, panels::showTab, Modifier.weight(1f).fillMaxHeight()) { tab ->
                        when (tab) {
                            StudioPanel.EXAM -> examPanel?.invoke(showEditor)
                            StudioPanel.PREVIEW -> Column {
                                // Sem cabeçalho nas abas: as ações do Preview ficam numa faixa acima dele.
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = spacing.stackMd, vertical = spacing.stackSm),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.stackSm, Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    previewActions(true, true)
                                }
                                preview()
                            }
                            else -> editor()
                        }
                    }
                }
            } else {
                if (examPanel != null) {
                    CollapsiblePanel(
                        title = examPanelTitle,
                        expanded = layout.exam,
                        onToggle = { toggle(StudioPanel.EXAM) },
                        modifier = if (layout.exam) {
                            Modifier.weight(EXAM_PANEL_WEIGHT).fillMaxHeight()
                        } else {
                            Modifier.width(RAIL_WIDTH).fillMaxHeight()
                        },
                    ) {
                        examPanel(showEditor)
                    }
                }
                CollapsiblePanel(
                    title = "Editor",
                    expanded = layout.editor,
                    onToggle = { toggle(StudioPanel.EDITOR) },
                    modifier = if (layout.editor) Modifier.weight(1f).fillMaxHeight() else Modifier.width(RAIL_WIDTH).fillMaxHeight(),
                ) {
                    editor()
                }
                // A largura do próprio painel decide se "Salvar como imagem" cabe com o rótulo.
                BoxWithConstraints(
                    if (layout.preview) Modifier.weight(1f).fillMaxHeight() else Modifier.width(RAIL_WIDTH).fillMaxHeight(),
                ) {
                    val compactActions = maxWidth < AcademicSizes.panelActionLabelMinWidth
                    val showStatus = maxWidth >= AcademicSizes.panelStatusMinWidth
                    CollapsiblePanel(
                        title = "Preview",
                        expanded = layout.preview,
                        onToggle = { toggle(StudioPanel.PREVIEW) },
                        edge = CollapseEdge.End,
                        modifier = Modifier.fillMaxSize(),
                        trailing = { previewActions(compactActions, showStatus) },
                    ) {
                        preview()
                    }
                }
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
                actions::onDiagnosticClick,
                Modifier.fillMaxSize(),
            )
        }
    }
}

/** Janela estreita com prova: um card com as abas Prova, Editor e Preview e o painel da aba escolhida. */
@Composable
private fun TabbedPanels(
    selected: StudioPanel,
    onSelect: (StudioPanel) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (StudioPanel) -> Unit,
) {
    PanelCard(modifier) {
        val tabs = PanelLayout.COMPACT_TABS
        PanelTabs(tabs.map(::tabLabel), selected = tabs.indexOf(selected), onSelect = { onSelect(tabs[it]) })
        Box(Modifier.weight(1f).fillMaxWidth()) { content(selected) }
    }
}

private fun tabLabel(panel: StudioPanel): String = when (panel) {
    StudioPanel.EXAM -> "Prova"
    StudioPanel.PREVIEW -> "Preview"
    else -> "Editor"
}

private val FILES_WIDTH = AcademicSizes.filesPanelWidth
private val RAIL_WIDTH = AcademicSizes.tabBarHeight
private val RAIL_HEIGHT = AcademicSizes.tabBarHeight
private val PROBLEMS_HEIGHT = AcademicSizes.problemsPanelHeight

/**
 * Peso do painel Prova ao lado do editor e do preview (peso 1 cada). Em 1280 dp, com os arquivos
 * recolhidos, dá à Prova mais que [dev.playground.designsystem.AcademicBreakpoints.CompactMax], e as questões
 * aparecem como abas em vez do seletor.
 */
private const val EXAM_PANEL_WEIGHT = 2.5f

@Composable
private fun EditorColumn(
    state: PlaygroundUiState,
    navigation: EditorNavigation?,
    onNavigationApplied: (EditorNavigation) -> Unit,
    actions: PlaygroundActions,
) {
    Column(Modifier.fillMaxHeight()) {
        EditorTabsBar(state.tabs, state.activeTab, actions::onTabSelected, actions::onTabClosed)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val value = state.editorValue
            if (value != null) {
                // Cada aba tem seu próprio scroll e foco.
                key(state.activeTab) {
                    CodeEditor(value, actions::onEditorChange, navigation, onNavigationApplied = onNavigationApplied, readOnly = state.editorReadOnly)
                }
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
