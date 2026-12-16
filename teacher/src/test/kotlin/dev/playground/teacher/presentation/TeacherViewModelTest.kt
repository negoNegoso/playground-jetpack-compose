package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamImageStore
import dev.playground.classroom.teacher.ExamTemplateStore
import dev.playground.classroom.teacher.SemesterStore
import dev.playground.teacher.update.StudentUpdateLibrary
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.updater.AppId
import dev.playground.updater.UpdateManager
import dev.playground.updater.install.Installer
import dev.playground.updater.install.ManualInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Ações do professor passando pelo ViewModel com o servidor real (portas livres) e cadastros em disco temporário. */
class TeacherViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dir: Path = Files.createTempDirectory("professor")
    private val server = ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)

    @AfterTest
    fun tearDown() {
        server.stop()
        scope.cancel()
    }

    private val templateStore = ExamTemplateStore(dir.resolve("provas.json"), ExamImageStore(dir.resolve("imagens-das-provas")))

    private fun viewModel(
        withStores: Boolean = true,
        server: ClassroomServer = this.server,
        addresses: () -> List<String> = { listOf("192.168.0.10") },
    ) = TeacherViewModel(
        server = server,
        scope = scope,
        addresses = addresses,
        // Sem a porta HTTP: a aula funciona sem distribuir atualização (como num firewall).
        studentUpdates = StudentUpdatesController(StudentUpdateLibrary(dir.resolve("biblioteca")), server, scope) { error("sem porta") },
        // Sem versão: não procura atualização na internet durante o teste.
        selfUpdate = UpdateManager(AppId.Teacher, null, null, dir.resolve("downloads"), Installer { ManualInstaller.plan(it) }, scope),
        templates = if (withStores) templateStore else null,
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
        vm.saveExamTemplate(null, "P1", 60, assignmentFolder())
        vm.noticeIs("Provas cadastradas indisponíveis.")
    }

    @Test
    fun `salvar pelo dialogo antigo avisa que falta dissertativa`() {
        val vm = viewModel()
        vm.saveExamTemplate(null, "P1", 60, assignmentFolder())
        vm.noticeIs("Não foi possível salvar a prova: Falta pelo menos uma questão dissertativa.")
        eventually("lista relida") { vm.examTemplates.value.isEmpty() }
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
    fun `prova nova sem pasta do enunciado nao e salva`() {
        val vm = viewModel()
        vm.saveExamTemplate(null, "P1", 60, folder = null)
        vm.noticeIs("Não foi possível salvar a prova: escolha a pasta do enunciado")
        eventually("lista relida") { vm.examTemplates.value.isEmpty() }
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
