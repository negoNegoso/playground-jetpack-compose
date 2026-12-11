package dev.playground.app.presentation

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.app.editor.EditorTabs
import dev.playground.app.exam.ExamModeController
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.export.WorkspaceExporter
import dev.playground.app.workspace.FileTree
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.app.workspace.WorkspaceStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.file.Path

/**
 * Coordena workspace, abas, editor e preview. Não conhece componentes de UI:
 * a tela só lê [state] e chama os métodos públicos.
 */
@OptIn(FlowPreview::class)
class PlaygroundViewModel(
    private val workspace: WorkspaceStore,
    private val pipeline: PreviewPipeline,
    private val examMode: ExamModeController,
    private val scope: CoroutineScope,
    defaultExample: Example,
    private val exporter: WorkspaceExporter = WorkspaceExporter(),
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
    private val noticeMillis: Long = DEFAULT_NOTICE_MILLIS,
) {
    /** Estado que não vem do disco: navegação, abas e cursor. */
    private data class SessionState(
        val tabs: EditorTabs = EditorTabs(),
        val expanded: Set<String> = emptySet(),
        val selected: String? = null,
        val editorValues: Map<String, TextFieldValue> = emptyMap(),
        val navigation: EditorNavigation? = null,
        val compilation: CompilationUiState = CompilationUiState(),
        val notice: String? = null,
    )

    private val session = MutableStateFlow(SessionState())
    private var navigationCounter = 0L
    private var noticeJob: Job? = null

    val state: StateFlow<PlaygroundUiState> =
        combine(workspace.snapshot, session, examMode.isEnabled, ::toUiState)
            .stateIn(scope, SharingStarted.Eagerly, toUiState(workspace.snapshot.value, session.value, examMode.isEnabled.value))

    init {
        if (workspace.snapshot.value.files.isEmpty()) addExample(defaultExample)
        else workspace.snapshot.value.files.keys.sorted().firstOrNull()?.let(::openFile)
        scope.launch { compileOnChanges() }
    }

    // region Árvore de arquivos

    fun onTreeItemClick(path: String) {
        if (workspace.snapshot.value.isFolder(path)) {
            session.update { it.copy(selected = path, expanded = it.expanded.toggle(path)) }
        } else {
            openFile(path)
        }
    }

    fun createFile(name: String): String? {
        WorkspacePaths.validateName(name)?.let { return it }
        val path = WorkspacePaths.join(targetFolder(), WorkspacePaths.asKotlinFileName(name))
        workspace.createFile(path, NEW_FILE_TEMPLATE)?.let { return it }
        openFile(path)
        return null
    }

    fun createFolder(name: String): String? {
        WorkspacePaths.validateName(name)?.let { return it }
        val path = WorkspacePaths.join(targetFolder(), name)
        workspace.createFolder(path)?.let { return it }
        session.update { it.copy(selected = path, expanded = it.expanded + ancestorsOf(path) + path) }
        return null
    }

    fun renameSelected(newName: String): String? {
        val from = session.value.selected ?: return null
        WorkspacePaths.validateName(newName)?.let { return it }
        val isFolder = workspace.snapshot.value.isFolder(from)
        val name = if (isFolder) newName else WorkspacePaths.asKotlinFileName(newName)
        val to = WorkspacePaths.join(WorkspacePaths.parentOf(from), name)
        workspace.rename(from, to)?.let { return it }
        session.update { state ->
            fun move(path: String) = if (WorkspacePaths.isSameOrInside(path, from)) to + path.removePrefix(from) else path
            state.copy(
                selected = to,
                tabs = state.tabs.renamed(from, to),
                expanded = state.expanded.map(::move).toSet(),
                editorValues = state.editorValues.mapKeys { (path, _) -> move(path) },
            )
        }
        return null
    }

    fun deleteSelected() {
        val path = session.value.selected ?: return
        workspace.delete(path)
        session.update { state ->
            state.copy(
                selected = null,
                tabs = state.tabs.removedUnder(path),
                editorValues = state.editorValues.filterKeys { !WorkspacePaths.isSameOrInside(it, path) },
            )
        }
    }

    /** Copia um exemplo para uma pasta nova (contador, contador-2, ...) e abre o Main.kt. */
    fun addExample(example: Example) {
        val snapshot = workspace.snapshot.value
        val folder = generateSequence(1) { it + 1 }
            .map { if (it == 1) example.id else "${example.id}-$it" }
            .first { !snapshot.exists(it) }
        example.files.forEach { (path, content) -> workspace.createFile(WorkspacePaths.join(folder, path), content) }
        session.update { it.copy(expanded = it.expanded + folder) }
        openFile(WorkspacePaths.join(folder, example.files.keys.first()))
    }

    // endregion

    // region Abas e editor

    fun openFile(path: String) = session.update {
        it.copy(tabs = it.tabs.open(path), selected = path, expanded = it.expanded + ancestorsOf(path))
    }

    fun closeTab(path: String) = session.update { it.copy(tabs = it.tabs.close(path)) }

    fun onEditorChange(value: TextFieldValue) {
        val path = session.value.tabs.active ?: return
        session.update { it.copy(editorValues = it.editorValues + (path to value)) }
        workspace.updateFile(path, value.text)
    }

    fun onDiagnosticClick(item: DiagnosticItem) {
        val path = item.workspacePath ?: return
        val line = item.diagnostic.line ?: return
        val content = workspace.snapshot.value.files[path] ?: return
        val offset = offsetOf(content, line, item.diagnostic.column ?: 1)
        openFile(path)
        session.update {
            it.copy(
                editorValues = it.editorValues + (path to TextFieldValue(content, TextRange(offset))),
                navigation = EditorNavigation(path, line, ++navigationCounter),
            )
        }
    }

    // endregion

    // region Modo prova e exportação

    fun onPasteBlocked() = showNotice("Modo prova: só é permitido colar o que foi copiado dentro do playground.")

    fun enableExamMode() {
        examMode.enable()
        showNotice("Modo prova ligado.")
    }

    /** Retorna mensagem de erro, ou null se desligou. */
    fun disableExamMode(password: String): String? {
        if (!examMode.disable(password)) return "Senha incorreta."
        showNotice("Modo prova desligado.")
        return null
    }

    fun export(target: ExportTarget, destination: Path) {
        val message = runCatching { exporter.export(workspace.snapshot.value, target, destination) }.fold(
            onSuccess = { count -> "Exportado ($count arquivo${if (count == 1) "" else "s"}): $destination" },
            onFailure = { "Não foi possível exportar: ${it.message}" },
        )
        showNotice(message)
    }

    private fun showNotice(message: String) {
        session.update { it.copy(notice = message) }
        noticeJob?.cancel()
        noticeJob = scope.launch {
            delay(noticeMillis)
            session.update { it.copy(notice = null) }
        }
    }

    // endregion

    fun onPreviewCrashed(error: Throwable) = session.update {
        it.copy(compilation = it.compilation.copy(preview = PreviewState.RuntimeError(error.describe())))
    }

    private suspend fun compileOnChanges() {
        combine(workspace.snapshot, session) { snapshot, state ->
            state.tabs.active?.let { CompileRequest(WorkspacePaths.projectOf(it), snapshot.projectSources(it)) }
        }
            .distinctUntilChanged()
            .debounce(debounceMillis)
            .collectLatest { request ->
                if (request == null || request.sources.isEmpty()) {
                    session.update { it.copy(compilation = CompilationUiState()) }
                    return@collectLatest
                }
                session.update { it.copy(compilation = it.compilation.copy(isCompiling = true)) }
                val result = pipeline.run(request)
                session.update { it.copy(compilation = result) }
            }
    }

    private fun toUiState(snapshot: WorkspaceSnapshot, state: SessionState, isExamMode: Boolean): PlaygroundUiState {
        val active = state.tabs.active
        val content = active?.let { snapshot.files[it] }
        val editorValue = content?.let {
            state.editorValues[active]?.takeIf { value -> value.text == content } ?: TextFieldValue(content)
        }
        return PlaygroundUiState(
            tree = FileTree.rows(snapshot, state.expanded),
            selectedPath = state.selected,
            tabs = state.tabs.open,
            activeTab = active,
            editorValue = editorValue,
            navigation = state.navigation,
            activeProject = active?.let(WorkspacePaths::projectOf),
            compilation = state.compilation,
            isExamMode = isExamMode,
            examRequiresPassword = examMode.requiresPasswordToDisable,
            notice = state.notice,
        )
    }

    /** Pasta onde criar itens novos: a selecionada, ou a pasta do arquivo selecionado. */
    private fun targetFolder(): String? {
        val selected = session.value.selected ?: return null
        return if (workspace.snapshot.value.isFolder(selected)) selected else WorkspacePaths.parentOf(selected)
    }

    private fun ancestorsOf(path: String): Set<String> =
        generateSequence(WorkspacePaths.parentOf(path)) { WorkspacePaths.parentOf(it) }.toSet()

    private fun Set<String>.toggle(item: String) = if (item in this) this - item else this + item

    companion object {
        const val DEFAULT_DEBOUNCE_MILLIS = 700L
        const val DEFAULT_NOTICE_MILLIS = 6_000L

        val NEW_FILE_TEMPLATE = """
            import androidx.compose.material3.*
            import androidx.compose.runtime.*

        """.trimIndent()

        /** Converte linha/coluna (começando em 1) para posição no texto. */
        internal fun offsetOf(text: String, line: Int, column: Int): Int {
            var offset = 0
            repeat(line - 1) {
                val next = text.indexOf('\n', offset)
                if (next < 0) return text.length
                offset = next + 1
            }
            val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
            return (offset + column - 1).coerceIn(offset, lineEnd)
        }
    }
}
