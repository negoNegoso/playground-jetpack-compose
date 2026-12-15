package dev.playground.app.presentation

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.app.editor.EditorTabs
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.export.WorkspaceExporter
import dev.playground.app.workspace.FileTree
import dev.playground.app.workspace.WorkspacePaths
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.designsystem.components.EditorNavigation
import dev.playground.engine.dependencies.BuildScriptEditor
import dev.playground.engine.dependencies.BuildScriptParser
import dev.playground.engine.dependencies.Library
import dev.playground.engine.dependencies.LibraryCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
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
        val librariesOpen: Boolean = false,
    )

    private val session = MutableStateFlow(SessionState())
    private var navigationCounter = 0L
    private var noticeJob: Job? = null

    /** Estado da tela, recalculado a cada mudança no workspace ou na sessão. */
    val state: StateFlow<PlaygroundUiState> =
        combine(workspace.snapshot, session, ::toUiState)
            .stateIn(scope, SharingStarted.Eagerly, toUiState(workspace.snapshot.value, session.value))

    init {
        // Sem despachar: já escuta antes de qualquer gravação começar.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            workspace.writeFailures.collect {
                closeTabsOfMissingFiles()
                showNotice("Não foi possível salvar no disco (${it.message}). Exporte o projeto para não perder o trabalho.")
            }
        }
        if (workspace.snapshot.value.files.isEmpty()) addExample(defaultExample)
        else workspace.snapshot.value.files.keys.sorted().firstOrNull()?.let(::openFile)
        scope.launch { compileOnChanges() }
    }

    // region Árvore de arquivos

    /** Clique na árvore: pasta abre/fecha, arquivo abre numa aba. */
    fun onTreeItemClick(path: String) {
        if (workspace.snapshot.value.isFolder(path)) {
            session.update { it.copy(selected = path, expanded = it.expanded.toggle(path)) }
        } else {
            openFile(path)
        }
    }

    /** Cria um .kt na pasta selecionada e abre. Retorna mensagem de erro ou null. */
    fun createFile(name: String): String? {
        WorkspacePaths.validateName(name)?.let { return it }
        val path = WorkspacePaths.join(targetFolder(), WorkspacePaths.asKotlinFileName(name))
        workspace.createFile(path, NEW_FILE_TEMPLATE)?.let { return it }
        openFile(path)
        return null
    }

    /** Cria uma pasta dentro da selecionada. Retorna mensagem de erro ou null. */
    fun createFolder(name: String): String? {
        WorkspacePaths.validateName(name)?.let { return it }
        val path = WorkspacePaths.join(targetFolder(), name)
        workspace.createFolder(path)?.let { return it }
        session.update { it.copy(selected = path, expanded = it.expanded + ancestorsOf(path) + path) }
        return null
    }

    /** Renomeia o item selecionado, levando junto abas e pastas abertas. Retorna mensagem de erro ou null. */
    fun renameSelected(newName: String): String? {
        val from = session.value.selected ?: return null
        WorkspacePaths.validateName(newName)?.let { return it }
        val isFolder = workspace.snapshot.value.isFolder(from)
        val name = if (isFolder) newName else WorkspacePaths.asWorkspaceFileName(newName)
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

    /** Apaga o item selecionado e fecha as abas que estavam dentro dele. */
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
        val folder = addProject(example.id, example.files)
        val first = example.files.keys.firstOrNull(WorkspacePaths::isKotlinFile) ?: example.files.keys.first()
        openFile(WorkspacePaths.join(folder, first))
    }

    /**
     * Enunciado do professor: vira uma pasta nova (nunca sobrescreve o que o
     * aluno já fez), aberta na árvore. Nada abre no editor sozinho: abrir
     * compila e roda o código, e qualquer máquina da rede pode se passar por
     * professor. Quem decide rodar é o aluno, com um clique.
     */
    fun importAssignment(title: String, files: Map<String, String>) {
        if (files.isEmpty()) {
            showNotice("O professor enviou \"$title\", mas nenhum arquivo pôde ser aberto aqui. Avise o professor.")
            return
        }
        val folder = addProject(WorkspacePaths.slugOf(title), files)
        showNotice("Novo enunciado do professor: \"$title\". Está na pasta $folder: clique num arquivo para abrir.")
    }

    /**
     * Prova começou: abre a pasta com o enunciado, igual ao enunciado normal, e devolve o nome da pasta.
     * Sem arquivos, avisa e não abre pasta (a prova continua, sem o enunciado aqui).
     */
    fun importExam(title: String, files: Map<String, String>): String? {
        if (files.isEmpty()) {
            showNotice("A prova \"$title\" começou, mas nenhum arquivo pôde ser aberto aqui. Avise o professor.")
            return null
        }
        val folder = addProject(WorkspacePaths.slugOf(title), files)
        showNotice("A prova \"$title\" começou. Os arquivos estão na pasta $folder.")
        return folder
    }

    /**
     * Copia [files] para uma pasta nova ([baseName], [baseName]-2, ...), já aberta na árvore.
     * A comparação ignora maiúsculas: no Windows e no Mac "Lista-1" e "lista-1" são a mesma pasta.
     */
    private fun addProject(baseName: String, files: Map<String, String>): String {
        val snapshot = workspace.snapshot.value
        val taken = (snapshot.files.keys + snapshot.folders).mapTo(mutableSetOf()) { it.substringBefore(WorkspacePaths.SEPARATOR).lowercase() }
        val folder = generateSequence(1) { it + 1 }
            .map { if (it == 1) baseName else "$baseName-$it" }
            .first { it.lowercase() !in taken }
        files.forEach { (path, content) -> workspace.createFile(WorkspacePaths.join(folder, path), content) }
        session.update { it.copy(expanded = it.expanded + folder) }
        return folder
    }

    // endregion

    // region Abas e editor

    /** Abre [path] numa aba, seleciona na árvore e abre as pastas acima. */
    fun openFile(path: String) = session.update {
        it.copy(tabs = it.tabs.open(path), selected = path, expanded = it.expanded + ancestorsOf(path))
    }

    /** Arquivo que saiu da memória (o disco recusou criar ou renomear): a aba fecha. */
    private fun closeTabsOfMissingFiles() {
        val files = workspace.snapshot.value.files
        session.update { state ->
            val tabs = state.tabs.open.filter { it !in files }.fold(state.tabs) { tabs, path -> tabs.close(path) }
            state.copy(tabs = tabs, selected = state.selected?.takeIf { it in files || workspace.snapshot.value.isFolder(it) })
        }
    }

    /** Fecha a aba de [path]. */
    fun closeTab(path: String) = session.update { it.copy(tabs = it.tabs.close(path)) }

    /** Texto ou cursor do editor mudou: guarda e agenda a gravação. */
    fun onEditorChange(value: TextFieldValue) {
        val path = session.value.tabs.active ?: return
        session.update { it.copy(editorValues = it.editorValues + (path to value)) }
        workspace.updateFile(path, value.text)
    }

    /** Clique num problema: abre o arquivo e leva o cursor à linha e coluna. */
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

    // region Modo prova (sempre ligado) e exportação

    /** Grava o que foi digitado e ainda não foi para o disco (antes de reiniciar para atualizar). */
    fun flushPendingSaves() = workspace.flushAll()

    /** O modo prova barrou uma cola de fora: avisa o aluno. */
    fun onPasteBlocked() = showNotice("Só é permitido colar o que foi copiado dentro do playground.")

    /** Salva [target] em [destination] e avisa o resultado (nunca lança exceção). */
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

    // region Bibliotecas

    /** Abre a tela Bibliotecas do projeto ativo (sem arquivo aberto não há projeto: não abre). */
    fun openLibraries() = session.update { it.copy(librariesOpen = it.tabs.active != null) }

    /** Fecha a tela Bibliotecas. */
    fun closeLibraries() = session.update { it.copy(librariesOpen = false) }

    /** Declara a biblioteca [id] no `build.gradle.kts` do projeto ativo (cria o arquivo se faltar). */
    fun addLibrary(id: String) = editBuildScript(id) { text, library -> BuildScriptEditor.add(text, library) }

    /** Tira a biblioteca [id] do `build.gradle.kts` do projeto ativo. */
    fun removeLibrary(id: String) = editBuildScript(id) { text, library -> text?.let { BuildScriptEditor.remove(it, library) } }

    private fun editBuildScript(id: String, edit: (String?, Library) -> String?) {
        val active = session.value.tabs.active ?: return
        val library = LibraryCatalog.all.firstOrNull { it.id == id } ?: return
        val path = WorkspacePaths.join(WorkspacePaths.projectOf(active), BuildScriptParser.FILE_NAME)
        val current = workspace.snapshot.value.files[path]
        val updated = edit(current, library) ?: return
        if (current == null) {
            workspace.createFile(path, updated)?.let(::showNotice)
        } else {
            workspace.updateFile(path, updated)
        }
    }

    // endregion

    /** O código do aluno lançou exceção no preview: mostra o erro no lugar dele. */
    fun onPreviewCrashed(error: Throwable) = session.update {
        it.copy(compilation = it.compilation.copy(preview = PreviewState.RuntimeError(error.describe())))
    }

    private suspend fun compileOnChanges() {
        combine(workspace.snapshot, session) { snapshot, state ->
            state.tabs.active?.let {
                CompileRequest(WorkspacePaths.projectOf(it), snapshot.projectSources(it), snapshot.buildScript(it))
            }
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

    private fun toUiState(snapshot: WorkspaceSnapshot, state: SessionState): PlaygroundUiState {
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
            notice = state.notice,
            // Só lê o build.gradle.kts com a tela aberta: nada a mais a cada tecla digitada.
            libraries = active?.takeIf { state.librariesOpen }?.let {
                LibrariesUiState(WorkspacePaths.projectOf(it), ProjectLibraries.rows(snapshot.buildScript(it)))
            },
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
