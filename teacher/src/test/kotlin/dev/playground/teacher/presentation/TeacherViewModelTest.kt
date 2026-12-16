package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamImageStore
import dev.playground.classroom.teacher.ExamTemplateStore
import dev.playground.classroom.teacher.SemesterStore
import dev.playground.designsystem.components.StatementImageUiState
import dev.playground.teacher.update.StudentUpdateLibrary
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.updater.AppId
import dev.playground.updater.UpdateManager
import dev.playground.updater.install.Installer
import dev.playground.updater.install.ManualInstaller
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Ações do professor passando pelo ViewModel com o servidor real (portas livres) e cadastros em disco temporário. */
class TeacherViewModelTest {
    /**
     * O handler segura a falha proposital de `salvar libera o botao mesmo quando onSaved lanca`: sem ele, a exceção
     * vai para o handler global e o kotlinx-coroutines-test a joga no próximo `runTest` (UncaughtExceptionsBeforeTest).
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })
    private val dir: Path = Files.createTempDirectory("professor")
    private val server = ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)

    @AfterTest
    fun tearDown() {
        server.stop()
        scope.cancel()
    }

    private val imageStore = ExamImageStore(dir.resolve("imagens-das-provas"))
    private val templateStore = ExamTemplateStore(dir.resolve("provas.json"), imageStore)

    private fun viewModel(
        withStores: Boolean = true,
        server: ClassroomServer = this.server,
        addresses: () -> List<String> = { listOf("192.168.0.10") },
        io: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO,
    ) = TeacherViewModel(
        ioDispatcher = io,
        server = server,
        scope = scope,
        addresses = addresses,
        // Sem a porta HTTP: a aula funciona sem distribuir atualização (como num firewall).
        studentUpdates = StudentUpdatesController(StudentUpdateLibrary(dir.resolve("biblioteca")), server, scope) { error("sem porta") },
        // Sem versão: não procura atualização na internet durante o teste.
        selfUpdate = UpdateManager(AppId.Teacher, null, null, dir.resolve("downloads"), Installer { ManualInstaller.plan(it) }, scope),
        templates = if (withStores) templateStore else null,
        images = if (withStores) imageStore else null,
        semesters = if (withStores) SemesterStore(dir.resolve("semestres.json")) else null,
    )

    /** Espera a condição assíncrona (IO e combine rodam em outras threads). */
    private fun eventually(what: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) fail("Não aconteceu: $what")
            Thread.sleep(20)
        }
    }

    private fun TeacherViewModel.noticeIs(text: String) = eventually("aviso \"$text\" (atual: ${state.value.notice})") { state.value.notice == text }

    private fun assignmentFolder(): Path = Files.createTempDirectory(dir, "Prova 1").also {
        Files.writeString(it.resolve("Main.kt"), "fun main() {}")
    }

    @Test
    fun `start abre a aula e mostra os enderecos`() {
        val vm = viewModel()
        vm.start()
        eventually("servidor rodando") { vm.state.value.server == ServerUiState.Running(listOf("192.168.0.10")) }
    }

    @Test
    fun `porta ocupada vira mensagem para o professor`() {
        ServerSocket(0).use { busy ->
            val blocked = ClassroomServer("Prof", scope, tcpPort = busy.localPort, discoveryPort = 0)
            val vm = viewModel(server = blocked)
            vm.start()
            eventually("falha") { vm.state.value.server is ServerUiState.Failed }
            val failed = assertIs<ServerUiState.Failed>(vm.state.value.server)
            assertTrue("Feche outra janela" in failed.message)
        }
    }

    @Test
    fun `refreshAddresses so atualiza com a aula aberta`() {
        var current = listOf("10.0.0.1")
        val vm = viewModel(addresses = { current })
        vm.refreshAddresses()
        assertEquals(ServerUiState.Starting, vm.state.value.server)
        vm.start()
        current = listOf("10.0.0.2")
        vm.refreshAddresses()
        eventually("endereço novo") { vm.state.value.server == ServerUiState.Running(listOf("10.0.0.2")) }
    }

    @Test
    fun `cria renomeia e remove semestre`() {
        val vm = viewModel()
        vm.saveSemester(null, "2026/2")
        vm.noticeIs("Semestre \"2026/2\" salvo.")
        eventually("semestre criado") { vm.semestersState.value.map { it.name } == listOf("2026/2") }
        val id = vm.semestersState.value.single().id

        vm.saveSemester(id, "2027/1")
        eventually("semestre renomeado") { vm.semestersState.value.map { it.name } == listOf("2027/1") }

        vm.removeSemester(id)
        eventually("semestre removido") { vm.semestersState.value.isEmpty() }
    }

    @Test
    fun `sem cadastro avisa que semestres e provas estao indisponiveis`() {
        val vm = viewModel(withStores = false)
        vm.saveSemester(null, "2026/2")
        vm.noticeIs("Semestres indisponíveis.")
        vm.saveExamTemplate(validEditor()) { fail("não deveria salvar") }
        vm.noticeIs("Provas cadastradas indisponíveis.")
    }

    private fun png(): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()

    /** Prova nova pronta para salvar: uma dissertativa com imagem nova e uma prática com projeto. */
    private fun validEditor(): ExamEditorState {
        val empty = ExamEditorState.empty().copy(title = "P1", timed = true, minutesText = "60")
        val (essay, practical) = empty.questions
        return empty
            .edit(essay.key) { it.copy(statement = "Explique.") }
            .attachImage(essay.key, "diagrama.png", png())
            .edit(practical.key) { it.copy(statement = "Programe.", project = ProjectDraft("p", mapOf("Main.kt" to "fun main() {}"))) }
    }

    @Test
    fun `salvar prova nova grava a imagem e chama onSaved com o id`() {
        val vm = viewModel()
        var savedId: String? = null
        vm.saveExamTemplate(validEditor()) { savedId = it }
        vm.noticeIs("Prova \"P1\" salva.")
        eventually("onSaved") { savedId != null }
        val saved = templateStore.all().single()
        assertEquals(saved.id, savedId)
        assertEquals(60, saved.durationMinutes)
        val imageId = assertNotNull(saved.questions[0].imageId)
        assertNotNull(imageStore.read(imageId))
        eventually("lista relida") { vm.examTemplates.value.map { it.id } == listOf(saved.id) }
    }

    @Test
    fun `editar prova mantem a imagem ja gravada e troca o titulo`() {
        val vm = viewModel()
        var savedId: String? = null
        vm.saveExamTemplate(validEditor()) { savedId = it }
        eventually("salva") { savedId != null }
        val original = templateStore.all().single()

        val editor = kotlinx.coroutines.runBlocking { vm.editorFor(original.id) }
        assertEquals("P1", editor.title)
        assertEquals(original.questions[0].imageId, editor.questions[0].image?.imageId)

        var editedId: String? = null
        vm.saveExamTemplate(editor.copy(title = "P1 revisada")) { editedId = it }
        eventually("editada") { editedId == original.id }
        val edited = templateStore.all().single()
        assertEquals("P1 revisada", edited.title)
        assertEquals(original.questions[0].imageId, edited.questions[0].imageId)
    }

    @Test
    fun `editorFor sem id ou com id desconhecido abre prova nova`() {
        val vm = viewModel()
        kotlinx.coroutines.runBlocking {
            assertNull(vm.editorFor(null).id)
            assertEquals(2, vm.editorFor("nao-existe").questions.size)
            assertNull(vm.editorFor("nao-existe").id)
        }
    }

    @Test
    fun `editorFor le o disco no ioDispatcher e nao na thread de quem chama`() {
        val readerThreads = java.util.concurrent.CopyOnWriteArrayList<String>()
        val io = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r, "io-teste").also { readerThreads += it.name }
        }.asCoroutineDispatcher()
        val vm = viewModel(io = io)
        val caller = Thread.currentThread().name
        val editor = kotlinx.coroutines.runBlocking { vm.editorFor(null) }
        assertEquals(2, editor.questions.size)
        assertTrue("io-teste" in readerThreads && caller != "io-teste")
    }

    @Test
    fun `previa da prova salva le as imagens do disco e traz a conferencia`() {
        val vm = viewModel()
        var savedId: String? = null
        vm.saveExamTemplate(validEditor()) { savedId = it }
        eventually("salva") { savedId != null }

        val preview = assertNotNull(kotlinx.coroutines.runBlocking { vm.previewFor(savedId!!) })

        assertEquals(savedId, preview.templateId)
        assertEquals("P1", preview.title)
        assertEquals("Faltam 60:00 · tempo parado", preview.timeText)
        assertEquals(StatementImageUiState.Ready(png()), preview.questions[0].image)
        assertTrue(CheckItem(true, "1 dissertativa e 1 prática") in preview.checks, "itens: ${preview.checks}")
    }

    @Test
    fun `previa de prova que nao existe mais e nula e abrir avisa`() {
        val vm = viewModel()
        assertNull(kotlinx.coroutines.runBlocking { vm.previewFor("nao-existe") })
        var opened = false
        vm.openExamPreview("nao-existe") { opened = true }
        vm.noticeIs("Prova cadastrada não encontrada.")
        assertFalse(opened)
    }

    @Test
    fun `abrir a previa entrega o estado pronto`() {
        val vm = viewModel()
        var savedId: String? = null
        vm.saveExamTemplate(validEditor()) { savedId = it }
        eventually("salva") { savedId != null }
        var opened: ExamPreviewUiState? = null
        vm.openExamPreview(savedId!!) { opened = it }
        eventually("prévia aberta") { opened?.templateId == savedId }
    }

    @Test
    fun `duas questoes com a mesma imagem nao deixam copia orfa`() {
        val vm = viewModel()
        val base = validEditor().addQuestion(QuestionKind.ESSAY)
        val novo = base.questions.last()
        val state = base.edit(novo.key) { it.copy(statement = "Outra.") }.attachImage(novo.key, "diagrama.png", png())
        assertEquals(state.questions[0].image, state.questions.last().image)
        var done = false
        vm.saveExamTemplate(state) { done = true }
        eventually("salva") { done }
        val ids = templateStore.all().single().questions.mapNotNull { it.imageId }
        assertEquals(2, ids.toSet().size)
        val files = Files.list(dir.resolve("imagens-das-provas")).use { it.count() }
        assertEquals(ids.size.toLong(), files)
    }

    @Test
    fun `salvar libera o botao mesmo quando onSaved lanca`() {
        val vm = viewModel()
        var first = false
        vm.saveExamTemplate(validEditor()) { first = true; error("falha na tela") }
        eventually("primeiro onSaved") { first }
        var second = false
        eventually("segundo salvar aceito") {
            vm.saveExamTemplate(validEditor()) { second = true }
            second
        }
    }

    @Test
    fun `falha ao salvar avisa e nao chama onSaved`() {
        val vm = viewModel()
        val semDissertativa = validEditor().let { s -> s.remove(s.questions[0].key) }
        var called = false
        vm.saveExamTemplate(semDissertativa) { called = true }
        vm.noticeIs("Não foi possível salvar a prova: Falta pelo menos uma questão dissertativa.")
        assertFalse(called)
        assertTrue(templateStore.all().isEmpty())
    }

    @Test
    fun `falha ao salvar apaga a imagem nova gravada na tentativa`() {
        val vm = viewModel()
        val imageDir = dir.resolve("imagens-das-provas")
        // A imagem está na prática; sem dissertativa o cadastro recusa depois de a imagem já ter sido gravada.
        val base = validEditor()
        val practical = base.questions[1]
        val comImagemNaPratica = base.edit(practical.key) { it }.attachImage(practical.key, "p.png", png())
            .let { s -> s.remove(s.questions[0].key) }
        var called = false
        vm.saveExamTemplate(comImagemNaPratica) { called = true }
        vm.noticeIs("Não foi possível salvar a prova: Falta pelo menos uma questão dissertativa.")
        assertFalse(called)
        val left = if (Files.exists(imageDir)) Files.list(imageDir).use { it.count() } else 0L
        assertEquals(0L, left)
    }

    @Test
    fun `clique duplo em salvar cria uma prova so e volta a liberar na falha`() {
        // O IO fica parado até o segundo clique, para o primeiro salvamento ainda estar rodando.
        val gate = java.util.concurrent.CountDownLatch(1)
        val gated = object : kotlinx.coroutines.CoroutineDispatcher() {
            override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) =
                kotlinx.coroutines.Dispatchers.IO.dispatch(context) { gate.await(); block.run() }
        }
        val vm = viewModel(io = gated)
        val ids = java.util.Collections.synchronizedList(mutableListOf<String>())
        vm.saveExamTemplate(validEditor()) { ids += it }
        vm.saveExamTemplate(validEditor()) { ids += it }
        gate.countDown()
        eventually("salva") { ids.isNotEmpty() }
        Thread.sleep(300)
        assertEquals(1, ids.size)
        assertEquals(1, templateStore.all().size)

        var failed = 0
        val invalid = validEditor().let { s -> s.remove(s.questions[0].key) }
        vm.saveExamTemplate(invalid, onFailed = { failed++ }) { }
        eventually("falhou") { failed == 1 }
        // Liberou: uma nova tentativa válida passa.
        vm.saveExamTemplate(validEditor()) { ids += it }
        eventually("salva de novo") { ids.size == 2 }
    }

    @Test
    fun `aplicar prova incompleta pede para editar`() {
        Files.writeString(
            dir.resolve("provas.json"),
            """[{"id":"velha","title":"Antiga","durationMinutes":null,"files":{"Main.kt":"fun main() {}"}}]""",
        )
        val vm = viewModel()
        vm.applyExamTemplate("velha")
        vm.noticeIs("A prova \"Antiga\" está incompleta. Edite antes de aplicar.")
        assertTrue(server.exam.runs.value.isEmpty())
    }

    @Test
    fun `duplica e aplica prova cadastrada`() {
        val vm = viewModel()
        val questions = listOf(
            ExamQuestion.Essay("Explique."),
            ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
        )
        val template = templateStore.add("P1", questions, 60).getOrThrow()
        vm.duplicateExamTemplate(template.id)
        eventually("prova duplicada") { vm.examTemplates.value.size == 2 }

        vm.applyExamTemplate(template.id)
        vm.noticeIs("Prova \"P1\" começou.")
        eventually("faixa da prova") { vm.exams.value.size == 1 }
    }

    @Test
    fun `aplicar prova manda as questoes e uma copia das imagens`() {
        val vm = viewModel()
        val bytes = png()
        val imageId = imageStore.put(bytes).getOrThrow()
        val questions = listOf(
            ExamQuestion.Essay("Explique.", imageId = imageId),
            ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
        )
        val template = templateStore.add("P1", questions, 60).getOrThrow()

        vm.applyExamTemplate(template.id)
        vm.noticeIs("Prova \"P1\" começou.")
        val run = server.exam.runs.value.single()
        assertEquals(questions, run.questions)
        assertEquals(bytes.toList(), run.images.getValue(imageId).toList())
    }

    @Test
    fun `imagem que nao abre vai sem ela e o professor e avisado`() {
        val vm = viewModel()
        val imageId = imageStore.put(png()).getOrThrow()
        val questions = listOf(
            ExamQuestion.Essay("Explique."),
            ExamQuestion.Practical("Programe.", imageId = imageId, project = mapOf("Main.kt" to "fun main() {}")),
        )
        val template = templateStore.add("P1", questions, 60).getOrThrow()
        Files.delete(dir.resolve("imagens-das-provas").resolve(imageId))

        vm.applyExamTemplate(template.id)
        vm.noticeIs("Prova \"P1\" começou. A imagem da questão 2 não abriu e foi enviada sem ela.")
        val run = server.exam.runs.value.single()
        assertNull(run.questions[1].imageId)
        assertTrue(run.images.isEmpty())
    }

    @Test
    fun `aplicar prova inexistente avisa`() {
        val vm = viewModel()
        vm.applyExamTemplate("nao-existe")
        vm.noticeIs("Prova cadastrada não encontrada.")
    }

    @Test
    fun `inicia prorroga e encerra prova pela pasta`() {
        val vm = viewModel()
        val folder = assignmentFolder()
        vm.startExam(folder, durationMinutes = 30)
        vm.noticeIs("Prova \"${folder.fileName}\" começou.")
        eventually("faixa da prova") { vm.exams.value.size == 1 }
        val examId = server.exam.runs.value.single().id
        // A pasta vira uma questão prática só, com os arquivos como projeto.
        assertEquals(
            listOf(ExamQuestion.Practical("Veja os arquivos do projeto.", project = mapOf("Main.kt" to "fun main() {}"))),
            server.exam.runs.value.single().questions,
        )

        vm.extendExam(examId, 10)
        vm.noticeIs("Prova prorrogada em 10 minutos.")
        vm.endExam(examId)
        vm.noticeIs("Prova encerrada. As entregas estão chegando.")
        vm.endExam(examId)
        vm.noticeIs("Esta prova já não está em andamento.")
        vm.extendExam("outra", 10)
        vm.noticeIs("Não foi possível prorrogar a prova.")
    }

    @Test
    fun `pasta grande demais para a rede nao vira prova`() {
        val vm = viewModel()
        // Dentro do limite do enunciado (500 mil caracteres), mas as quebras de linha dobram no JSON.
        val folder = Files.createTempDirectory(dir, "Grande").also {
            Files.writeString(it.resolve("A.kt"), "\n".repeat(300_000))
            Files.writeString(it.resolve("B.kt"), "\n".repeat(200_000))
        }
        vm.startExam(folder, durationMinutes = null)
        vm.noticeIs("A pasta é grande demais para enviar como prova.")
        assertTrue(server.exam.runs.value.isEmpty())
    }

    @Test
    fun `prova cadastrada grande demais para a rede avisa e nao vira prova`() {
        val vm = viewModel()
        // Dentro do limite da prova (300 mil caracteres), mas caracteres de controle viram 6 no JSON.
        val project = mapOf("Main.kt" to "\u0001".repeat(250_000))
        val template = templateStore.add(
            "Grande",
            listOf(ExamQuestion.Essay("Explique."), ExamQuestion.Practical("Programe.", project = project)),
            null,
        ).getOrThrow()
        vm.applyExamTemplate(template.id)
        vm.noticeIs("A prova \"Grande\" é grande demais para enviar aos alunos.")
        assertTrue(server.exam.runs.value.isEmpty())
    }

    @Test
    fun `iniciar prova de pasta inexistente explica o erro`() {
        val vm = viewModel()
        vm.startExam(dir.resolve("sumiu"), durationMinutes = null)
        eventually("erro") { vm.state.value.notice?.startsWith("Não foi possível iniciar a prova") == true }
    }

    @Test
    fun `enunciado e aviso contam os alunos alcancados`() {
        val vm = viewModel()
        vm.sendAssignment(assignmentFolder())
        eventually("enviado") { vm.state.value.notice?.startsWith("Enunciado") == true && "0 alunos" in vm.state.value.notice!! }

        vm.sendAnnouncement("   ")
        vm.sendAnnouncement(" Faltam 10 minutos ")
        vm.noticeIs("Aviso enviado para 0 alunos.")
    }

    @Test
    fun `filtro por prova e aluno aberto`() {
        val vm = viewModel()
        vm.setExamFilter("p1")
        assertEquals("p1", vm.examFilterState.value)
        vm.setExamFilter(null)
        assertNull(vm.examFilterState.value)

        // Aluno que não está na grade não abre tela de detalhe.
        vm.openStudent("ninguem")
        eventually("estado recalculado") { vm.state.value.detail == null }
        vm.closeStudent()
        assertNull(vm.state.value.detail)
    }

    @Test
    fun `aviso de monitoramento vai para as configuracoes da aula`() {
        val vm = viewModel()
        vm.setShowMonitoringNotice(false)
        eventually("aviso desligado") { !vm.state.value.showMonitoringNotice }
        vm.setShowMonitoringNotice(true)
        eventually("aviso ligado") { vm.state.value.showMonitoringNotice }
    }
}
