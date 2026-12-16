package dev.playground.classroom

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.ConnectionState
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamDeliveryStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Aluno de ponta a ponta: recebe a prova, o professor encerra, a entrega sai sozinha e o comprovante chega. */
class ExamClientTest {
    private val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    private fun pratica(files: Map<String, String>) = listOf(ExamQuestion.Practical("Veja os arquivos do projeto.", project = files))

    @Test
    fun entregaSaiSozinhaQuandoAProvaTermina() = runBlocking {
        val dir = Files.createTempDirectory("entregas-cliente")
        val pendingDir = Files.createTempDirectory("pendentes-cliente")
        val server = ClassroomServer(
            "Prof", parent, tcpPort = 0, discoveryPort = 0,
            keepAliveMillis = 50_000, readTimeoutMillis = 5_000,
            deliveries = ExamDeliveryStore(dir),
        )
        val port = server.start()
        val client = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-07", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
            examAnswers = { mapOf("Main.kt" to "fun main() { println(\"ok\") }") },
            pendingDir = pendingDir,
        )
        client.start()
        withTimeout(10_000) { while (client.state.value !is ConnectionState.Connected) delay(20) }
        assertTrue(server.startExam("Prova 1", pratica(mapOf("Main.kt" to "fun main() {}")), emptyMap(), durationMinutes = null))
        withTimeout(10_000) { while (client.exam.value == null) delay(20) }
        assertTrue(server.endExam()) // prova sem horário: só termina quando o professor encerra
        withTimeout(10_000) { while (client.exam.value?.receipt == null) delay(20) }

        assertNotNull(client.exam.value!!.receipt)
        assertTrue(Files.walk(dir).anyMatch { it.fileName.toString() == "Main.kt" })
        withTimeout(5_000) { while (!pendingDir.toFile().listFiles().isNullOrEmpty()) delay(20) }

        client.stop()
        server.stop()
        dir.toFile().deleteRecursively()
        pendingDir.toFile().deleteRecursively()
        Unit
    }
}
