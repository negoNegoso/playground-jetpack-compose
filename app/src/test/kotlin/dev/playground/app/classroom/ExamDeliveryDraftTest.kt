package dev.playground.app.classroom

import dev.playground.app.exam.ExamFolderStore
import dev.playground.app.exam.ExamWorkspace
import dev.playground.app.presentation.ExamPanelViewModel
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.workspace.InMemoryWorkspaceRepository
import dev.playground.app.workspace.WorkspaceStore
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A entrega sai na thread de rede, logo que o professor encerra ou o aluno clica "Entregar agora".
 * O texto digitado há menos de 500 ms (ainda sem gravar em `questao-N.md`) tem que ir junto.
 * Ligação igual à do `Main.kt`: a entrega vem do painel, que soma os rascunhos ao que está no disco.
 * O professor é falso: só guarda o que o aluno mandou.
 */
class ExamDeliveryDraftTest {
    /** Uma thread só, como a Main do Compose: o painel e o workspace vivem nela. */
    private val mainExecutor = Executors.newSingleThreadExecutor()
    private val main = mainExecutor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + main)

    private val exam = ExamInfo(
        id = "p1",
        title = "Prova 1",
        questions = listOf(
            ExamQuestionInfo(ExamQuestionInfo.ESSAY, "Explique.", emptyMap(), image = null),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Programe.", mapOf("Main.kt" to "fun main() {}"), image = null),
        ),
        endsAtMillis = null,
        serverNowMillis = 0L,
    )
    private val teacherSocket = ServerSocket(0)

    /** O que o professor falso manda depois da prova (ex.: o fim). */
    private val toStudent = LinkedBlockingQueue<TeacherMessage>()
    private val submissions = CopyOnWriteArrayList<StudentMessage.ExamSubmission>()
    private val teacher = thread(isDaemon = true) {
        runCatching {
            val channel = JsonLineChannel(teacherSocket.accept())
            channel.receive(StudentMessage.serializer())
            channel.send(TeacherMessage.serializer(), TeacherMessage.Welcome("Falso", ClassroomSettings()))
            channel.send(TeacherMessage.serializer(), TeacherMessage.ExamStarted(exam))
            thread(isDaemon = true) {
                runCatching { while (true) channel.send(TeacherMessage.serializer(), toStudent.take()) }
            }
            while (true) {
                val message = channel.receive(StudentMessage.serializer()) ?: break
                if (message is StudentMessage.ExamSubmission) submissions += message
            }
        }
    }

    @AfterTest
    fun tearDown() {
        scope.cancel()
        teacherSocket.close()
        teacher.join(1_000)
        mainExecutor.shutdownNow()
    }

    private class Student(val controller: ClassroomController, val panel: ExamPanelViewModel)

    private fun student(): Student {
        val workspace = WorkspaceStore(InMemoryWorkspaceRepository(), scope)
        val examWorkspace = ExamWorkspace(workspace, ExamFolderStore(Files.createTempDirectory("entrega").resolve("pastas.json")))
        var panel: ExamPanelViewModel? = null
        val controller = ClassroomController.create(
            MutableStateFlow(PlaygroundUiState()),
            scope,
            discovery = { listOf(TeacherEndpoint("127.0.0.1", teacherSocket.localPort)) },
            onExamStarted = examWorkspace::open,
            onExamEnded = { folders ->
                panel?.flushPendingAnswers()
                examWorkspace.lock(folders)
            },
            examDelivery = { folders -> panel?.delivery(folders) ?: examWorkspace.delivery(folders) },
        )!!
        // Gravação bem depois do fim do teste: a resposta fica só no rascunho do painel.
        panel = ExamPanelViewModel(
            controller.examView, controller.examFolders, examWorkspace, workspace.snapshot, scope,
            onOpenFile = {}, saveDelayMillis = 60_000,
        )
        return Student(controller, panel)
    }

    private suspend fun type(student: Student, text: String) = withTimeout(10_000) {
        while (student.panel.state.value?.essay?.enabled != true) delay(20)
        withContext(main) { student.panel.typeAnswer(text) }
    }

    private suspend fun delivered(): Map<String, String> = withTimeout(10_000) {
        while (submissions.isEmpty()) delay(20)
        submissions.last().files
    }

    @Test
    fun `fim da prova entrega o texto digitado ha menos de 500 ms`() = runBlocking {
        val student = student()
        type(student, "O remember guarda o valor")

        toStudent.put(TeacherMessage.ExamEnded(exam.id, serverNowMillis = 1L))

        assertEquals("O remember guarda o valor", delivered()["questao-1.md"])
    }

    @Test
    fun `entregar agora leva o texto digitado ha menos de 500 ms`() = runBlocking {
        val student = student()
        type(student, "Resposta ainda sem gravar")

        student.controller.submitNow()

        assertEquals("Resposta ainda sem gravar", delivered()["questao-1.md"])
    }

    @Test
    fun `entregar agora de novo leva o texto mais novo`() = runBlocking {
        val student = student()
        type(student, "Primeira versão")
        student.controller.submitNow()
        assertEquals("Primeira versão", delivered()["questao-1.md"])

        withContext(main) { student.panel.typeAnswer("Primeira versão, corrigida") }
        student.controller.submitNow()

        withTimeout(10_000) { while (submissions.size < 2) delay(20) }
        assertEquals("Primeira versão, corrigida", submissions.last().files["questao-1.md"])
    }
}
