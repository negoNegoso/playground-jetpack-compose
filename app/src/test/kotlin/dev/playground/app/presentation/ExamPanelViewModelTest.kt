package dev.playground.app.presentation

import dev.playground.app.exam.ExamFolderStore
import dev.playground.app.exam.ExamFolders
import dev.playground.app.exam.ExamWorkspace
import dev.playground.app.workspace.InMemoryWorkspaceRepository
import dev.playground.app.workspace.WorkspaceSnapshot
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ImageRef
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.student.ExamView
import dev.playground.classroom.student.QuestionImage
import dev.playground.designsystem.components.StatementImageUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExamPanelViewModelTest {

    private val figura = ImageRef("fig.png", bytes = 3, sha256 = "x")

    /** Prova 1: dissertativa com imagem, prática com `Login.kt` e dissertativa sem imagem. */
    private val view = ExamView(
        examId = "p1",
        title = "Prova 1",
        questions = listOf(
            ExamQuestionInfo(ExamQuestionInfo.ESSAY, "Explique o estado.", emptyMap(), image = figura),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Arrume o login.", mapOf("Login.kt" to "fun Login() {}"), image = null),
            ExamQuestionInfo(ExamQuestionInfo.ESSAY, "Explique a recomposição.", emptyMap(), image = null),
        ),
        images = mapOf("fig.png" to QuestionImage.Loading),
        endsAtMillis = null,
        serverNowMillis = 0L,
        startedAtMillis = 0L,
        receivedAtMillis = 0L,
    )

    private val opened = mutableListOf<String>()

    /** Quantas vezes o painel leu o relógio (o tique do "Salvo há…"). */
    private var clockReads = 0

    /** Erros que o painel registrou. */
    private val logged = mutableListOf<Throwable>()

    private inner class Fixture(
        scope: TestScope,
        initial: WorkspaceSnapshot,
        saved: ExamFolders?,
        screenScope: CoroutineScope = scope.backgroundScope,
    ) {
        val workspace = WorkspaceStore(InMemoryWorkspaceRepository(initial), scope.backgroundScope, StandardTestDispatcher(scope.testScheduler))
        private val folderStore = ExamFolderStore(Files.createTempDirectory("painel").resolve("pastas.json")).also { store -> saved?.let(store::put) }
        val exam = ExamWorkspace(workspace, folderStore)
        val examView = MutableStateFlow<ExamView?>(null)
        val folders = MutableStateFlow<ExamFolders?>(null)
        val allExams = MutableStateFlow<List<ExamView>>(emptyList())
        val viewModel = ExamPanelViewModel(
            exam = examView,
            folders = folders,
            examWorkspace = exam,
            workspace = workspace.snapshot,
            scope = screenScope,
            saveScope = scope.backgroundScope,
            onOpenFile = { opened += it },
            clock = {
                clockReads++
                scope.testScheduler.currentTime
            },
            onError = { logged += it },
            allExams = allExams,
        )

        fun start(v: ExamView = view) {
            examView.value = v
            folders.value = exam.open(v)
        }
    }

    private fun TestScope.fixture(initial: WorkspaceSnapshot = WorkspaceSnapshot(), saved: ExamFolders? = null) =
        Fixture(this, initial, saved).also { runCurrent() }

    @Test
    fun `resposta digitada e gravada mesmo se a tela cair antes da pausa`() = runTest {
        // A tela do app tem o próprio escopo: um erro não tratado nela cancela tudo que roda nele.
        val screen = CoroutineScope(backgroundScope.coroutineContext + Job(backgroundScope.coroutineContext[Job]))
        val f = Fixture(this, WorkspaceSnapshot(), null, screenScope = screen).also { runCurrent() }
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("O estado")
        screen.cancel()
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals("O estado", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
    }

    @Test
    fun `sem prova o painel nao aparece`() = runTest {
        val f = fixture()
        assertNull(f.viewModel.state.value)
    }

    @Test
    fun `prova comeca e o painel mostra as abas e a primeira questao`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        val state = assertNotNull(f.viewModel.state.value)
        assertEquals(listOf("Questão 1", "Questão 2", "Questão 3"), state.tabs.map { it.label })
        assertEquals(listOf("Dissertativa", "Prática", "Dissertativa"), state.tabs.map { it.kindLabel })
        assertEquals(0, state.selected)
        assertEquals("Explique o estado.", state.statement)
        assertEquals(StatementImageUiState.Loading, state.image)
        assertEquals("", state.essay?.text)
        assertEquals("0 de 20 000 caracteres", state.essay?.counterText)
        assertNull(state.project)
    }

    @Test
    fun `digitar grava questao-1 md depois de 500 ms`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("O estado")
        runCurrent()
        assertEquals("O estado", f.viewModel.state.value?.essay?.text, "a caixa mostra o texto na hora")
        advanceTimeBy(499)
        runCurrent()
        assertEquals("", f.workspace.snapshot.value.files["prova-1/questao-1.md"], "ainda não gravou")

        advanceTimeBy(1)
        runCurrent()
        assertEquals("O estado", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
        assertEquals("Salvo há 1 s em questao-1.md", f.viewModel.state.value?.essay?.savedText)
        assertEquals("8 de 20 000 caracteres", f.viewModel.state.value?.essay?.counterText)
    }

    @Test
    fun `digitando a resposta sem parar grava pelo menos a cada 2 s`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        // Uma tecla a cada 100 ms por 2,5 s: a pausa de 500 ms nunca chega.
        repeat(25) { key ->
            f.viewModel.typeAnswer("x".repeat(key + 1))
            advanceTimeBy(100)
            runCurrent()
        }

        assertEquals("x".repeat(20), f.workspace.snapshot.value.files["prova-1/questao-1.md"], "aos 2 s grava o que havia")
    }

    @Test
    fun `prova encerrada antes da gravacao atrasada nao mostra erro`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("resposta")
        // A prova acaba e as pastas travam com a gravação da pausa ainda na fila (ela não vê o fim).
        f.examView.value = view.copy(ended = true)
        f.folders.value?.let(f.exam::lock)
        advanceTimeBy(3_000)
        runCurrent()

        assertNull(f.viewModel.state.value?.essay?.saveError, "nada de \"não foi salva\" depois do fim")
        assertEquals("resposta", f.viewModel.delivery(f.folders.value!!)["questao-1.md"], "a entrega leva o texto")
    }

    @Test
    fun `cada tecla adia a gravacao e grava so o ultimo texto`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("a")
        advanceTimeBy(300)
        f.viewModel.typeAnswer("ab")
        advanceTimeBy(300)
        runCurrent()
        assertEquals("", f.workspace.snapshot.value.files["prova-1/questao-1.md"], "600 ms depois da 1ª tecla, mas 300 ms da última")

        f.viewModel.typeAnswer("abc")
        advanceTimeBy(501)
        runCurrent()
        assertEquals("abc", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
    }

    @Test
    fun `aba vira respondida com texto nao vazio`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        assertFalse(f.viewModel.state.value!!.tabs[0].answered)

        f.viewModel.typeAnswer("   ")
        runCurrent()
        assertFalse(f.viewModel.state.value!!.tabs[0].answered, "só espaços não contam")

        f.viewModel.typeAnswer("Resposta")
        runCurrent()
        assertTrue(f.viewModel.state.value!!.tabs[0].answered)
    }

    @Test
    fun `pratica vira respondida quando o codigo muda`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        assertFalse(f.viewModel.state.value!!.tabs[1].answered)

        f.workspace.updateFile("prova-1-questao-2/Login.kt", "fun Login() { /* do aluno */ }")
        runCurrent()

        assertTrue(f.viewModel.state.value!!.tabs[1].answered)
    }

    @Test
    fun `resposta e cortada em 20 000 caracteres`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("a".repeat(25_000))
        advanceTimeBy(600)
        runCurrent()

        assertEquals(20_000, f.viewModel.state.value?.essay?.text?.length)
        assertEquals("20 000 de 20 000 caracteres", f.viewModel.state.value?.essay?.counterText)
        assertEquals(20_000, f.workspace.snapshot.value.files["prova-1/questao-1.md"]?.length)
    }

    @Test
    fun `app reaberto no meio da prova mostra a resposta guardada`() = runTest {
        // O app fechou: as pastas guardadas e a resposta no disco são tudo o que sobrou.
        val f = fixture(
            WorkspaceSnapshot(mapOf("prova-1/questao-1.md" to "Já escrevi isto."), setOf("prova-1")),
            saved = ExamFolders("p1", "prova-1", emptyMap()),
        )
        f.start()
        runCurrent()

        assertEquals("Já escrevi isto.", f.viewModel.state.value?.essay?.text)
        assertTrue(f.viewModel.state.value!!.tabs[0].answered)
        assertEquals("Salvo em questao-1.md", f.viewModel.state.value?.essay?.savedText)
    }

    @Test
    fun `selecionar a pratica mostra o botao para abrir o projeto`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.select(1)
        runCurrent()
        val state = f.viewModel.state.value!!
        assertEquals(1, state.selected)
        assertEquals("Arrume o login.", state.statement)
        assertEquals(StatementImageUiState.None, state.image)
        assertNull(state.essay)
        assertEquals("Abrir Login.kt", state.project?.openLabel)

        f.viewModel.openProject(1)
        assertEquals(listOf("prova-1-questao-2/Login.kt"), opened)
    }

    @Test
    fun `cada dissertativa tem a sua resposta`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("primeira")
        f.viewModel.select(2)
        f.viewModel.typeAnswer("terceira")
        advanceTimeBy(600)
        runCurrent()

        assertEquals("primeira", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
        assertEquals("terceira", f.workspace.snapshot.value.files["prova-1/questao-3.md"])
        f.viewModel.select(0)
        runCurrent()
        assertEquals("primeira", f.viewModel.state.value?.essay?.text)
    }

    @Test
    fun `imagem segue o que chegou do professor e falha vira Failed`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        assertNull(f.viewModel.state.value?.imageViewer)

        f.examView.value = view.copy(images = mapOf("fig.png" to QuestionImage.Ready(byteArrayOf(1, 2, 3))))
        runCurrent()
        assertEquals(StatementImageUiState.Ready(byteArrayOf(1, 2, 3)), f.viewModel.state.value?.image)
        f.viewModel.openImage(0)
        runCurrent()
        assertEquals("Questão 1 · imagem", f.viewModel.state.value?.imageViewer?.title)
        f.viewModel.closeImage()
        runCurrent()
        assertNull(f.viewModel.state.value?.imageViewer)

        f.examView.value = view.copy(images = mapOf("fig.png" to QuestionImage.Failed))
        runCurrent()
        assertEquals(StatementImageUiState.Failed, f.viewModel.state.value?.image)
        f.viewModel.openImage(0)
        runCurrent()
        assertNull(f.viewModel.state.value?.imageViewer, "imagem que falhou não abre")
    }

    @Test
    fun `fim da prova desabilita a caixa e entregue o painel some`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        assertEquals(true, f.viewModel.state.value?.essay?.enabled)

        f.examView.value = view.copy(ended = true)
        runCurrent()
        assertEquals(false, f.viewModel.state.value?.essay?.enabled)
        f.viewModel.typeAnswer("depois do fim")
        advanceTimeBy(600)
        runCurrent()
        assertEquals("", f.workspace.snapshot.value.files["prova-1/questao-1.md"])

        val receipt = TeacherMessage.ExamReceipt("p1", 0L, fileCount = 2, code = "ABC123", droppedFiles = 0, lateByNetwork = false)
        f.examView.value = view.copy(ended = true, receipt = receipt)
        runCurrent()
        assertNull(f.viewModel.state.value)
    }

    @Test
    fun `entregue com outra prova aberta o painel fica so para leitura`() = runTest {
        // Sem isso o painel some e volta a cada troca de aba, e o layout dos painéis do aluno recomeça.
        val f = fixture()
        val receipt = TeacherMessage.ExamReceipt("p1", 0L, fileCount = 2, code = "ABC123", droppedFiles = 0, lateByNetwork = false)
        val entregue = view.copy(ended = true, receipt = receipt)
        val outra = view.copy(examId = "p2", title = "PDMII")
        f.allExams.value = listOf(entregue, outra)
        f.examView.value = outra
        f.folders.value = f.exam.open(outra)
        runCurrent()
        // Troca de aba como no app: só a prova mostrada muda; a lista já estava em dia.
        f.examView.value = entregue
        runCurrent()
        assertEquals(false, assertNotNull(f.viewModel.state.value).essay?.enabled)

        f.allExams.value = listOf(entregue, outra.copy(ended = true, receipt = receipt.copy(examId = "p2")))
        runCurrent()
        assertNull(f.viewModel.state.value)
    }

    @Test
    fun `entregar agora trava a caixa antes do fim`() = runTest {
        // Visto no teste regressivo da v3.0.0: depois de "Entregar agora" o aluno seguia digitando e nada disso ia.
        val f = fixture()
        f.start()
        runCurrent()
        val receipt = TeacherMessage.ExamReceipt("p1", 0L, fileCount = 2, code = "ABC123", droppedFiles = 0, lateByNetwork = false)
        f.examView.value = view.copy(receipt = receipt)
        runCurrent()
        assertEquals(false, f.viewModel.state.value?.essay?.enabled)
        f.viewModel.typeAnswer("depois de entregar")
        advanceTimeBy(600)
        runCurrent()
        assertEquals("", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
    }

    @Test
    fun `flush grava na hora o que ainda esperava`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("última frase")
        f.viewModel.flushPendingAnswers()

        assertEquals("última frase", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
    }

    @Test
    fun `gravacao recusada mostra um aviso curto`() = runTest {
        // Mexeram nas pastas fora do app (a árvore não deixa): há uma pasta no lugar do arquivo da resposta.
        val conflict = WorkspaceSnapshot(folders = setOf("prova-1", "prova-1/questao-1.md"))
        val f = fixture(conflict, saved = ExamFolders(view.examId, "prova-1", emptyMap()))
        f.start()
        runCurrent()

        f.viewModel.typeAnswer("resposta")
        advanceTimeBy(600)
        runCurrent()

        assertEquals(
            "A resposta não foi salva (Já existe um item com esse nome.). Avise o professor.",
            f.viewModel.state.value?.essay?.saveError,
        )
    }

    @Test
    fun `entrega leva o texto digitado ainda sem gravar`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        f.viewModel.typeAnswer("primeira")
        f.viewModel.select(2)
        f.viewModel.typeAnswer("terceira, digitada agora")
        advanceTimeBy(100)
        runCurrent()

        val delivery = f.viewModel.delivery(f.folders.value!!)

        assertEquals("primeira", delivery["questao-1.md"])
        assertEquals("terceira, digitada agora", delivery["questao-3.md"])
        assertEquals("fun Login() {}", delivery["questao-2/Login.kt"])
        assertEquals("", f.workspace.snapshot.value.files["prova-1/questao-3.md"], "ainda não gravou")
    }

    @Test
    fun `entrega de outra prova ignora os rascunhos desta`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        f.viewModel.typeAnswer("rascunho da p1")

        val other = ExamFolders("p2", "prova-1", emptyMap(), essays = setOf(1))

        assertEquals("", f.viewModel.delivery(other)["questao-1.md"])
    }

    /** Segunda prova aberta ao mesmo tempo (v3.0.0). */
    private val view2 = view.copy(examId = "p2", title = "Prova 2")

    @Test
    fun `trocar de prova antes da pausa grava o texto na prova em que foi digitado`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        f.viewModel.typeAnswer("resposta da p1")
        f.start(view2)
        runCurrent()
        advanceTimeBy(501)
        runCurrent()

        assertEquals("resposta da p1", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
        assertEquals("", f.workspace.snapshot.value.files["prova-2/questao-1.md"])
        assertEquals("", f.viewModel.state.value?.essay?.text, "o painel da p2 começa vazio")
    }

    @Test
    fun `voltar para a prova mantem a questao aberta`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        f.viewModel.select(2)
        f.start(view2)
        runCurrent()
        assertEquals(0, f.viewModel.state.value?.selected)
        f.start()
        runCurrent()
        assertEquals(2, f.viewModel.state.value?.selected)
    }

    @Test
    fun `entrega de uma prova leva o rascunho dela mesmo com outra escolhida`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        val p1 = f.folders.value!!
        f.viewModel.typeAnswer("rascunho da p1")
        f.start(view2)
        runCurrent()

        assertEquals("rascunho da p1", f.viewModel.delivery(p1)["questao-1.md"])
        assertEquals("", f.viewModel.delivery(f.folders.value!!)["questao-1.md"])
    }

    @Test
    fun `flush grava o rascunho de cada prova na sua pasta`() = runTest {
        val f = fixture()
        f.start()
        runCurrent()
        f.viewModel.typeAnswer("da p1")
        f.start(view2)
        runCurrent()
        f.viewModel.typeAnswer("da p2")
        f.viewModel.flushPendingAnswers()
        runCurrent()

        assertEquals("da p1", f.workspace.snapshot.value.files["prova-1/questao-1.md"])
        assertEquals("da p2", f.workspace.snapshot.value.files["prova-2/questao-1.md"])
    }

    @Test
    fun `relogio so anda com prova em andamento`() = runTest {
        val f = fixture()
        clockReads = 0
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(clockReads <= 1, "sem prova o relógio não tiquetaqueia ($clockReads leituras)")

        f.start()
        runCurrent()
        clockReads = 0
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(clockReads >= 10, "com prova o relógio anda a cada segundo ($clockReads leituras)")

        f.examView.value = view.copy(ended = true)
        runCurrent()
        clockReads = 0
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(clockReads <= 1, "prova encerrada para o relógio ($clockReads leituras)")
    }

    @Test
    fun `erro ao montar o painel e registrado e vira um aviso`() = runTest {
        val f = fixture()
        // Mapa de imagens que quebra ao ser lido: o painel não pode sumir calado.
        val broken = object : AbstractMap<String, QuestionImage>() {
            override val entries: Set<Map.Entry<String, QuestionImage>> get() = error("imagens quebradas")
        }
        f.examView.value = view.copy(images = broken)
        advanceTimeBy(3_000)
        runCurrent()

        val state = assertNotNull(f.viewModel.state.value, "o painel continua na tela")
        assertEquals(ExamPanelViewModel.PANEL_FAILED, state.failure)
        assertEquals(listOf("imagens quebradas"), logged.map { it.message })
    }
}
