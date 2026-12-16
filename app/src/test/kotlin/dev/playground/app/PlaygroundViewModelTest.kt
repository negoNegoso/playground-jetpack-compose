package dev.playground.app

import androidx.compose.ui.text.input.TextFieldValue
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.presentation.CompileRequest
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.app.presentation.PlaygroundViewModel
import dev.playground.app.presentation.PreviewPipeline
import dev.playground.app.presentation.PreviewState
import dev.playground.app.preview.ExportResult
import dev.playground.app.workspace.EXAM_STRUCTURE_MESSAGE
import dev.playground.app.workspace.InMemoryWorkspaceRepository
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.designsystem.components.LibraryRowStatus
import dev.playground.engine.CompilationResult
import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity
import dev.playground.engine.SourceCompiler
import dev.playground.engine.dependencies.Library
import dev.playground.engine.dependencies.LibraryCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaygroundViewModelTest {

    private val example = Example("contador", "Contador", "", mapOf("Main.kt" to "fun App() {}"))
    private val compiled = mutableListOf<Set<String>>()
    private var nextResult: CompilationResult = CompilationResult.Success(Path.of("."), emptyList(), 10)

    private val libraries = mutableListOf<Set<Library>>()

    private val compiler = SourceCompiler { sources, libs ->
        libraries += libs
        compiled += sources.map { it.name }.filterNot { it.startsWith("PlaygroundGenerated") }.toSet()
        nextResult
    }

    private fun TestScope.viewModel(initial: WorkspaceSnapshot = WorkspaceSnapshot()): Pair<PlaygroundViewModel, InMemoryWorkspaceRepository> {
        val repository = InMemoryWorkspaceRepository(initial)
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = WorkspaceStore(repository, backgroundScope, ioDispatcher = dispatcher)
        val pipeline = PreviewPipeline(compiler, { Result.success({}) }, dispatcher)
        return PlaygroundViewModel(store, pipeline, backgroundScope, example, debounceMillis = 100) to repository
    }

    /** O debounce roda no backgroundScope, que o advanceUntilIdle ignora: avançamos o relógio manualmente. */
    private fun TestScope.settle() {
        advanceTimeBy(1_000)
        runCurrent()
    }

    @Test
    fun `workspace vazio recebe o exemplo padrao, aberto e compilado`() = runTest {
        val (vm, repository) = viewModel()
        settle()

        assertEquals("contador/Main.kt", vm.state.value.activeTab)
        assertEquals("contador", vm.state.value.activeProject)
        assertIs<PreviewState.Ready>(vm.state.value.compilation.preview)
        assertEquals(setOf("contador/Main.kt"), repository.snapshot.files.keys)
    }

    @Test
    fun `compila so o projeto do arquivo ativo`() = runTest {
        val (vm, _) = viewModel(
            WorkspaceSnapshot(mapOf("a/Main.kt" to "1", "a/ui/Card.kt" to "2", "b/Main.kt" to "3")),
        )
        settle()
        vm.openFile("b/Main.kt")
        settle()

        assertEquals(listOf(setOf("Main.kt", "ui/Card.kt"), setOf("Main.kt")), compiled)
    }

    @Test
    fun `editar o build gradle kts recompila com as bibliotecas declaradas`() = runTest {
        val icons = LibraryCatalog.materialIconsExtended
        val (vm, _) = viewModel(
            WorkspaceSnapshot(mapOf("a/Main.kt" to "fun App() {}", "a/build.gradle.kts" to "")),
        )
        settle()
        vm.openFile("a/build.gradle.kts")
        vm.onEditorChange(TextFieldValue("dependencies { ${icons.declaration} }"))
        settle()

        assertTrue(icons !in libraries.first())
        assertTrue(icons in libraries.last())
        assertEquals(setOf("Main.kt"), compiled.last())
    }

    @Test
    fun `bibliotecas criam e editam o build gradle kts do projeto ativo`() = runTest {
        val icons = LibraryCatalog.materialIconsExtended
        val (vm, repository) = viewModel(WorkspaceSnapshot(mapOf("a/telas/Inicio.kt" to "fun App() {}")))
        settle()
        assertNull(vm.state.value.libraries)

        vm.openLibraries()
        runCurrent()
        val closed = vm.state.value.libraries!!
        assertEquals("a", closed.project)
        assertEquals(LibraryRowStatus.Available, closed.rows.first { it.id == icons.id }.status)

        vm.addLibrary(icons.id)
        settle()
        assertTrue(icons.declaration in repository.snapshot.files.getValue("a/build.gradle.kts"))
        assertEquals(LibraryRowStatus.Added, vm.state.value.libraries!!.rows.first { it.id == icons.id }.status)
        assertTrue(icons in libraries.last(), "recompila com a biblioteca")

        vm.removeLibrary(icons.id)
        settle()
        assertTrue(icons.declaration !in repository.snapshot.files.getValue("a/build.gradle.kts"))

        vm.closeLibraries()
        runCurrent()
        assertNull(vm.state.value.libraries)
    }

    @Test
    fun `tela bibliotecas fica presa ao projeto em que abriu`() = runTest {
        val icons = LibraryCatalog.materialIconsExtended
        val (vm, repository) = viewModel(WorkspaceSnapshot(mapOf("a/Main.kt" to "1", "b/Main.kt" to "2")))
        settle()
        vm.openFile("a/Main.kt")
        vm.openLibraries()
        vm.openFile("b/Main.kt")
        vm.closeTab("a/Main.kt")
        runCurrent()
        assertEquals("a", vm.state.value.libraries!!.project)

        vm.addLibrary(icons.id)
        settle()
        assertTrue("a/build.gradle.kts" in repository.snapshot.files)
        assertTrue("b/build.gradle.kts" !in repository.snapshot.files)

        vm.closeLibraries()
        vm.closeTab("b/Main.kt")
        vm.openFile("a/Main.kt")
        runCurrent()
        assertNull(vm.state.value.libraries, "fechada não reabre sozinha")
    }

    @Test
    fun `sem arquivo aberto a tela bibliotecas nao abre`() = runTest {
        val (vm, _) = viewModel()
        settle()
        vm.closeTab(vm.state.value.activeTab!!)

        vm.openLibraries()
        runCurrent()

        assertNull(vm.state.value.libraries)
    }

    @Test
    fun `digitacao rapida compila uma vez e grava no repositorio`() = runTest {
        val (vm, repository) = viewModel()
        settle()

        listOf("a", "ab", "abc").forEach { vm.onEditorChange(TextFieldValue(it)) }
        settle()

        assertEquals(2, compiled.size)
        assertEquals("abc", repository.snapshot.files["contador/Main.kt"])
    }

    @Test
    fun `criar arquivo usa a pasta selecionada e abre o arquivo`() = runTest {
        val (vm, _) = viewModel()
        vm.onTreeItemClick("contador")

        assertNull(vm.createFile("Tela"))
        settle()
        assertEquals("contador/Tela.kt", vm.state.value.activeTab)
        assertNotNull(vm.createFile("Tela"), "nome repetido deve dar erro")
    }

    @Test
    fun `renomear pasta acompanha as abas abertas`() = runTest {
        val (vm, _) = viewModel()
        vm.onTreeItemClick("contador")

        assertNull(vm.renameSelected("meu-app"))
        settle()

        assertEquals(listOf("meu-app/Main.kt"), vm.state.value.tabs)
    }

    /** Achado 4 da revisão final: apagar uma pasta da prova pela árvore é recusado com um aviso curto. */
    @Test
    fun `apagar pasta da prova pela arvore mostra aviso e nao apaga`() = runTest {
        val repository = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("prova/questao-1.md" to "resposta"), setOf("prova")))
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = WorkspaceStore(repository, backgroundScope, ioDispatcher = dispatcher)
        val vm = PlaygroundViewModel(store, PreviewPipeline(compiler, { Result.success({}) }, dispatcher), backgroundScope, example)
        store.protectStructure(listOf("prova", "prova/questao-1.md"))
        vm.onTreeItemClick("prova")

        vm.deleteSelected()
        settle()

        assertEquals(EXAM_STRUCTURE_MESSAGE, vm.state.value.notice)
        assertEquals("resposta", repository.snapshot.files["prova/questao-1.md"])
    }

    @Test
    fun `adicionar o mesmo exemplo duas vezes cria pastas diferentes`() = runTest {
        val (vm, _) = viewModel()
        vm.addExample(example)
        settle()

        assertEquals("contador-2/Main.kt", vm.state.value.activeTab)
    }

    @Test
    fun `erro so no arquivo gerado indica que falta a funcao App`() = runTest {
        nextResult = CompilationResult.Failure(
            listOf(Diagnostic(Severity.ERROR, "Unresolved reference 'App'", file = "PlaygroundGeneratedEntry.kt")),
            10,
        )
        val (vm, _) = viewModel()
        settle()

        assertEquals(PreviewState.MissingEntry, vm.state.value.compilation.preview)
        assertEquals(emptyList(), vm.state.value.compilation.diagnostics)
    }

    @Test
    fun `clique no erro abre o arquivo e posiciona o cursor na linha`() = runTest {
        val (vm, _) = viewModel(WorkspaceSnapshot(mapOf("p/Main.kt" to "linha1\nlinha2", "p/Outro.kt" to "x\ny")))
        settle()
        val error = DiagnosticItem(Diagnostic(Severity.ERROR, "erro", "Outro.kt", line = 2, column = 1), "p/Outro.kt")

        vm.onDiagnosticClick(error)
        settle()

        assertEquals("p/Outro.kt", vm.state.value.activeTab)
        assertEquals(2, vm.state.value.editorValue!!.selection.start)
        assertEquals(2, vm.state.value.navigation!!.line)
    }

    @Test
    fun `crash no preview vira erro de execucao`() = runTest {
        val (vm, _) = viewModel()
        settle()

        vm.onPreviewCrashed(IllegalStateException("boom"))
        runCurrent()

        assertEquals(PreviewState.RuntimeError("IllegalStateException: boom"), vm.state.value.compilation.preview)
    }

    @Test
    fun `converte linha e coluna em posicao do texto`() {
        assertEquals(0, PlaygroundViewModel.offsetOf("ab\ncd", 1, 1))
        assertEquals(4, PlaygroundViewModel.offsetOf("ab\ncd", 2, 2))
        assertEquals(5, PlaygroundViewModel.offsetOf("ab\ncd", 2, 99))
    }

    @Test
    fun `exporta o arquivo aberto e avisa onde salvou`() = runTest {
        val (vm, _) = viewModel()
        vm.onEditorChange(TextFieldValue("fun App() { /* resposta */ }"))
        val destination = Files.createTempDirectory("saida").resolve("Main.kt")

        vm.export(ExportTarget.SingleFile("contador/Main.kt"), destination)
        runCurrent()

        assertEquals("fun App() { /* resposta */ }", destination.readText())
        assertEquals(true, vm.state.value.notice?.startsWith("Exportado (1 arquivo)"))
    }

    @Test
    fun `aviso de cola bloqueada some sozinho`() = runTest {
        val (vm, _) = viewModel()
        vm.onPasteBlocked()
        runCurrent()
        assertNotNull(vm.state.value.notice)

        advanceTimeBy(PlaygroundViewModel.DEFAULT_NOTICE_MILLIS + 1)
        runCurrent()
        assertNull(vm.state.value.notice)
    }

    @Test
    fun `enunciado do professor vira pasta nova sem sobrescrever o trabalho do aluno`() = runTest {
        val (vm, repository) = viewModel()
        settle()
        vm.importAssignment("Lista 1 — Navegação", mapOf("README.md" to "leia", "telas/Main.kt" to "fun App() {}"))
        vm.importAssignment("Lista 1 — Navegação", mapOf("Main.kt" to "fun App() { /* v2 */ }"))
        settle()

        // Nada do professor abre (e roda) sozinho: o aluno continua onde estava.
        assertEquals("contador/Main.kt", vm.state.value.activeTab)
        assertTrue("lista-1-navegacao/telas/Main.kt" in repository.snapshot.files)
        assertEquals("fun App() { /* v2 */ }", repository.snapshot.files["lista-1-navegacao-2/Main.kt"])
        assertEquals("fun App() {}", repository.snapshot.files["contador/Main.kt"])
        assertTrue(vm.state.value.notice!!.contains("Lista 1"))
    }

    @Test
    fun `resposta da prova abre so para leitura no editor e o projeto da questao nao`() = runTest {
        val repository = InMemoryWorkspaceRepository(
            WorkspaceSnapshot(
                mapOf("prova-1/questao-1.md" to "resposta", "prova-1-questao-2/Main.kt" to "fun App() {}"),
                setOf("prova-1", "prova-1-questao-2"),
            ),
        )
        val dispatcher = StandardTestDispatcher(testScheduler)
        val store = WorkspaceStore(repository, backgroundScope, ioDispatcher = dispatcher)
        val pipeline = PreviewPipeline(compiler, { Result.success({}) }, dispatcher)
        val vm = PlaygroundViewModel(store, pipeline, backgroundScope, example, debounceMillis = 100)
        store.markReadOnlyInEditor("prova-1")
        vm.importExam("Prova 1", dev.playground.app.exam.ExamFolders("p1", "prova-1", mapOf(2 to "prova-1-questao-2")))
        settle()

        vm.openFile("prova-1/questao-1.md")
        settle()
        assertTrue(vm.state.value.editorReadOnly)
        vm.onEditorChange(TextFieldValue("mudou no editor"))
        settle()
        assertEquals("resposta", repository.snapshot.files["prova-1/questao-1.md"])
        assertTrue(vm.state.value.notice!!.contains("Prova 1"))

        vm.openFile("prova-1-questao-2/Main.kt")
        settle()
        assertEquals(false, vm.state.value.editorReadOnly)
    }

    @Test
    fun `enunciado sem nenhum arquivo valido avisa o aluno`() = runTest {
        val (vm, repository) = viewModel()
        settle()
        val before = repository.snapshot

        vm.importAssignment("Lista 3", emptyMap())
        settle()

        assertEquals(before, repository.snapshot)
        assertTrue(vm.state.value.notice!!.contains("nenhum arquivo"))
    }

    @Test
    fun `enunciado nao usa pasta do aluno que so muda maiusculas`() = runTest {
        val (vm, repository) = viewModel(WorkspaceSnapshot(mapOf("Lista-1/Main.kt" to "trabalho do aluno"), setOf("Lista-1")))
        settle()

        vm.importAssignment("Lista 1", mapOf("Main.kt" to "do professor"))
        settle()

        assertEquals("trabalho do aluno", repository.snapshot.files["Lista-1/Main.kt"])
        assertEquals("do professor", repository.snapshot.files["lista-1-2/Main.kt"])
    }

    @Test
    fun `erro ao gravar no disco avisa o aluno`() = runTest {
        val repository = object : dev.playground.app.workspace.WorkspaceRepository by InMemoryWorkspaceRepository() {
            override fun writeFile(path: String, content: String) = throw java.io.IOException("disco cheio")
            override fun createFile(path: String, content: String) = throw java.io.IOException("disco cheio")
        }
        val store = WorkspaceStore(repository, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))
        val pipeline = PreviewPipeline(compiler, { Result.success({}) }, StandardTestDispatcher(testScheduler))
        val vm = PlaygroundViewModel(store, pipeline, backgroundScope, example, debounceMillis = 100)
        settle()

        assertTrue(vm.state.value.notice!!.contains("salvar"), vm.state.value.notice)
    }

    @Test
    fun `renomear arquivo de texto mantem a extensao`() = runTest {
        val (vm, repository) = viewModel(WorkspaceSnapshot(mapOf("lista/LEIAME.md" to "leia", "lista/Main.kt" to "fun App() {}"), setOf("lista")))
        vm.onTreeItemClick("lista/LEIAME.md")
        assertNull(vm.renameSelected("notas.md"))
        vm.onTreeItemClick("lista/Main.kt")
        assertNull(vm.renameSelected("Tela"))
        settle()

        assertEquals(setOf("lista/notas.md", "lista/Tela.kt"), repository.snapshot.files.keys)
    }

    @Test
    fun `aba de arquivo que o disco recusou fecha sozinha`() = runTest {
        val disk = InMemoryWorkspaceRepository(
            WorkspaceSnapshot(mapOf("contador/Main.kt" to "fun App() {}", "contador/Nova.kt" to "do disco"), setOf("contador")),
        )
        val blind = object : dev.playground.app.workspace.WorkspaceRepository by disk {
            override fun load() = WorkspaceSnapshot(mapOf("contador/Main.kt" to "fun App() {}"), setOf("contador"))
        }
        val store = WorkspaceStore(blind, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))
        val pipeline = PreviewPipeline(compiler, { Result.success({}) }, StandardTestDispatcher(testScheduler))
        val vm = PlaygroundViewModel(store, pipeline, backgroundScope, example, debounceMillis = 100)
        vm.onTreeItemClick("contador/Main.kt")
        assertNull(vm.createFile("Nova"))
        settle()

        assertEquals(listOf("contador/Main.kt"), vm.state.value.tabs)
        assertEquals("do disco", disk.snapshot.files["contador/Nova.kt"])
    }

    @Test
    fun `salvar imagem do preview sugere o nome do arquivo aberto e avisa nome e tamanho`() = runTest {
        val (vm, _) = viewModel(WorkspaceSnapshot(mapOf("tela/Login.kt" to "fun App() {}"), setOf("tela")))
        vm.openFile("tela/Login.kt")
        settle()
        var suggested: String? = null
        vm.savePreviewImage { name ->
            suggested = name
            ExportResult.Saved(Path.of("/tmp/wire/Login.png"), 412, 732)
        }
        runCurrent()

        assertEquals("Login.png", suggested)
        assertEquals("Imagem salva: Login.png (412×732)", vm.state.value.notice)
    }

    @Test
    fun `erro ao salvar imagem avisa e o app segue`() = runTest {
        val (vm, _) = viewModel()
        settle()
        vm.savePreviewImage { ExportResult.Failed("disco cheio") }
        runCurrent()

        assertEquals("Não foi possível salvar a imagem: disco cheio", vm.state.value.notice)
        // O app segue: a próxima tentativa funciona normalmente.
        vm.savePreviewImage { ExportResult.Saved(Path.of("/tmp/wire/Main.png"), 10, 20) }
        runCurrent()
        assertEquals("Imagem salva: Main.png (10×20)", vm.state.value.notice)
    }

    @Test
    fun `cancelar o salvar imagem nao mostra aviso`() = runTest {
        val (vm, _) = viewModel()
        settle()
        vm.savePreviewImage { ExportResult.Cancelled }
        runCurrent()

        assertNull(vm.state.value.notice)
    }
}
