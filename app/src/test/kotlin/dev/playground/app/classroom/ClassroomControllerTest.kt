package dev.playground.app.classroom

import dev.playground.app.exam.ExamFolders
import dev.playground.app.presentation.CompilationUiState
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.presentation.PreviewState
import dev.playground.app.ui.components.PreviewCapture
import dev.playground.classroom.protocol.CompileStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassroomControllerTest {
    @Test
    fun `rede quebrada nao afeta o playground`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        var attempts = 0
        val controller = ClassroomController.create(MutableStateFlow(PlaygroundUiState()), scope, discovery = {
            attempts++
            throw java.net.SocketException("Network is unreachable")
        })
        assertNotNull(controller)
        while (attempts < 2) delay(50)
        assertEquals(ClassroomUiState(), controller.state.value) // sem aviso, sem escolha: tela normal
        assertTrue(scope.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
        scope.cancel()
    }

    @Test
    fun `endereco digitado invalido vira mensagem e nao excecao`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val controller = ClassroomController.create(MutableStateFlow(PlaygroundUiState()), scope, discovery = { emptyList() })!!
        assertNotNull(controller.connectTo("192.168.0.10:porta"))
        assertNull(controller.connectTo("127.0.0.1:1"))
        scope.cancel()
    }

    @Test
    fun `status do aluno resume a compilacao`() {
        val withErrors = PlaygroundUiState(
            activeTab = "contador/Main.kt",
            activeProject = "contador",
            compilation = CompilationUiState(preview = PreviewState.CompileError(errorCount = 4)),
        )
        val status = StudentStatusMapper.from(withErrors)
        assertEquals(CompileStatus.Errors, status.compile)
        assertEquals(4, status.errorCount)
        assertEquals("contador", status.project)

        assertEquals(CompileStatus.Idle, StudentStatusMapper.from(PlaygroundUiState()).compile)
        assertEquals(
            CompileStatus.Compiling,
            StudentStatusMapper.from(withErrors.copy(compilation = CompilationUiState(isCompiling = true))).compile,
        )
    }

    @Test
    fun `codigo do projeto aberto chega ao professor`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val server = dev.playground.classroom.teacher.ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)
        val port = server.start()
        val workspace = MutableStateFlow(dev.playground.app.workspace.WorkspaceSnapshot(mapOf("aula/Main.kt" to "fun App() {}"), setOf("aula")))
        val playground = MutableStateFlow(PlaygroundUiState(activeTab = "aula/Main.kt", activeProject = "aula"))
        ClassroomController.create(
            playground,
            scope,
            discovery = { listOf(dev.playground.classroom.discovery.TeacherEndpoint("127.0.0.1", port)) },
            workspace = workspace,
        )!!

        kotlinx.coroutines.withTimeout(10_000) {
            while (server.liveWork.work.value.values.firstOrNull()?.code == null) delay(50)
        }
        assertEquals(mapOf("Main.kt" to "fun App() {}"), server.liveWork.work.value.values.single().code!!.files)
        server.stop()
        scope.cancel()
    }

    @Test
    fun `captura que lanca nao derruba o playground`() = runBlocking {
        val escaped = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> escaped += e })
        val server = dev.playground.classroom.teacher.ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)
        val port = server.start()
        var attempts = 0
        val controller = ClassroomController.create(
            MutableStateFlow(PlaygroundUiState()),
            scope,
            discovery = { listOf(dev.playground.classroom.discovery.TeacherEndpoint("127.0.0.1", port)) },
            frameIntervalMillis = 20,
        )!!
        controller.attachPreviewCapture(PreviewCapture {
            attempts++
            error("preview quebrado")
        })

        kotlinx.coroutines.withTimeout(10_000) { while (attempts < 3) delay(20) }
        assertEquals(emptyList(), escaped.map { it.toString() })
        assertNull(server.liveWork.work.value.values.firstOrNull()?.frame)
        assertTrue(scope.coroutineContext[kotlinx.coroutines.Job]!!.isActive)
        server.stop()
        scope.cancel()
    }

    @Test
    fun `prova que comeca expoe a prova e as pastas abertas para o painel`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val server = dev.playground.classroom.teacher.ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)
        val port = server.start()
        val controller = ClassroomController.create(
            MutableStateFlow(PlaygroundUiState()),
            scope,
            discovery = { listOf(dev.playground.classroom.discovery.TeacherEndpoint("127.0.0.1", port)) },
            onExamStarted = { view -> ExamFolders(view.examId, "prova-1", mapOf(2 to "prova-1-questao-2")) },
        )!!
        assertNull(controller.examView.value)
        assertNull(controller.examFolders.value)
        kotlinx.coroutines.withTimeout(10_000) { while (!controller.state.value.isConnected) delay(20) }

        val questions = listOf(
            dev.playground.classroom.protocol.ExamQuestion.Essay("Explique."),
            dev.playground.classroom.protocol.ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
        )
        assertTrue(server.startExam("Prova 1", questions, emptyMap(), durationMinutes = null))
        kotlinx.coroutines.withTimeout(10_000) { while (controller.examFolders.value == null) delay(20) }

        val view = assertNotNull(controller.examView.value)
        assertEquals(ExamFolders(view.examId, "prova-1", mapOf(2 to "prova-1-questao-2")), controller.examFolders.value)
        server.stop()
        scope.cancel()
    }

    @Test
    fun `duas provas ao mesmo tempo mostram abas e a nova nao rouba a escolhida`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val server = dev.playground.classroom.teacher.ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)
        val port = server.start()
        val locked = java.util.concurrent.CopyOnWriteArrayList<String>()
        val controller = ClassroomController.create(
            MutableStateFlow(PlaygroundUiState()),
            scope,
            discovery = { listOf(dev.playground.classroom.discovery.TeacherEndpoint("127.0.0.1", port)) },
            onExamStarted = { view -> ExamFolders(view.examId, view.title.lowercase(), emptyMap(), essays = setOf(1)) },
            onExamEnded = { locked += it.answers },
        )!!
        kotlinx.coroutines.withTimeout(10_000) { while (!controller.state.value.isConnected) delay(20) }
        val questions = listOf(dev.playground.classroom.protocol.ExamQuestion.Essay("Explique."))

        assertTrue(server.startExam("LDDM", questions, emptyMap(), durationMinutes = 30))
        kotlinx.coroutines.withTimeout(10_000) { while (controller.examFolders.value == null) delay(20) }
        assertNull(controller.examTabs.value, "com uma prova só não há abas")
        assertEquals("Prova", controller.examPanelTitle.value)

        assertTrue(server.startExam("PDMII", questions, emptyMap(), durationMinutes = 60))
        kotlinx.coroutines.withTimeout(10_000) { while (controller.examTabs.value == null) delay(20) }
        val tabs = controller.examTabs.value!!
        assertEquals(listOf("LDDM", "PDMII"), tabs.exams.map { it.title })
        assertEquals(listOf(false, true), tabs.exams.map { it.isNew })
        assertEquals("LDDM", controller.examView.value?.title, "a prova nova não rouba a tela")
        assertEquals("lddm", controller.examFolders.value?.answers)
        assertEquals("Prova · LDDM", controller.examPanelTitle.value)

        controller.selectExam(tabs.exams[1].id)
        kotlinx.coroutines.withTimeout(10_000) { while (controller.examFolders.value?.answers != "pdmii") delay(20) }
        assertEquals("PDMII", controller.examView.value?.title)
        kotlinx.coroutines.withTimeout(10_000) { while (controller.exam.value?.title != "PDMII") delay(20) }

        assertTrue(server.endExam(tabs.exams[0].id))
        kotlinx.coroutines.withTimeout(10_000) { while (locked.isEmpty()) delay(20) }
        assertEquals(listOf("lddm"), locked.toList(), "só as pastas da prova que acabou travam")
        server.stop()
        scope.cancel()
    }

    /** Achado 3 da revisão final: o app reabre depois do fim; as pastas guardadas viram a entrega, atrasada por rede. */
    @Test
    fun `app que reabre depois do fim entrega as pastas guardadas e trava`() = runBlocking {
        val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val server = dev.playground.classroom.teacher.ClassroomServer("Prof", serverScope, tcpPort = 0, discoveryPort = 0)
        val port = server.start()
        val machine = { dev.playground.classroom.protocol.MachineInfo("PC-R", "aluno", "Linux") }
        val discovery = dev.playground.classroom.discovery.TeacherDiscovery {
            listOf(dev.playground.classroom.discovery.TeacherEndpoint("127.0.0.1", port))
        }
        // O aluno recebe a prova e fecha o app no meio dela.
        val first = dev.playground.classroom.student.ClassroomClient(discovery, serverScope, machine = machine, retryMillis = 10)
        first.start()
        kotlinx.coroutines.withTimeout(10_000) { while (first.state.value !is dev.playground.classroom.student.ConnectionState.Connected) delay(20) }
        val questions = listOf(
            dev.playground.classroom.protocol.ExamQuestion.Essay("Explique."),
            dev.playground.classroom.protocol.ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
        )
        assertTrue(server.startExam("Prova 1", questions, emptyMap(), durationMinutes = null))
        kotlinx.coroutines.withTimeout(10_000) { while (first.exams.value.lastOrNull() == null) delay(20) }
        val saved = ExamFolders(first.exams.value.lastOrNull()!!.examId, "prova-1", mapOf(2 to "prova-1-questao-2"))
        first.stop()
        assertTrue(server.endExam())

        val locked = mutableListOf<ExamFolders>()
        val reopenedScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        ClassroomController.create(
            MutableStateFlow(PlaygroundUiState()), reopenedScope, discovery = discovery, machine = machine,
            savedExamFolders = { id -> saved.takeIf { it.examId == id } },
            onExamEnded = { locked += it },
            examDelivery = { mapOf("questao-1.md" to "Resposta.") },
        )!!
        kotlinx.coroutines.withTimeout(10_000) { while (server.exam.runs.value.single().deliveries["PC-R"] == null) delay(20) }

        val delivery = server.exam.runs.value.single().deliveries.getValue("PC-R")
        assertTrue(delivery.lateByNetwork)
        assertEquals(mapOf("questao-1.md" to "Resposta."), delivery.files)
        assertEquals(listOf(saved), locked)
        reopenedScope.cancel()
        server.stop()
        serverScope.cancel()
    }
}
