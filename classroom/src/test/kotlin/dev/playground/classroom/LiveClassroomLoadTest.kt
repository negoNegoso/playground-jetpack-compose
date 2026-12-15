package dev.playground.classroom

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.teacher.ClassroomServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Teste de carga do código ao vivo (PES-11): uma turma cheia de alunos mandando código e foto
 * ao mesmo tempo para um professor. Mede se todos entram como online, se todos chegam com
 * foto e quanto tempo a leitura da lista de presença leva durante a carga.
 *
 * Não mede CPU do aluno nem a repintura da tela do professor: isso precisa de máquina de verdade.
 */
class LiveClassroomLoadTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clients = mutableListOf<ClassroomClient>()
    private lateinit var server: ClassroomServer

    @AfterTest
    fun tearDown() {
        clients.forEach { it.stop() }
        if (::server.isInitialized) server.stop()
        scope.cancel()
    }

    private val code = LiveCode("aula", "Main.kt", mapOf("Main.kt" to "fun App() {}"), emptyList())
    private val png = ByteArrayOutputStream()
        .also { ImageIO.write(BufferedImage(640, 480, BufferedImage.TYPE_INT_RGB), "png", it) }
        .toByteArray()

    @Test
    fun `turma de 40 alunos com codigo e foto chega inteira ao professor`() = runBlocking {
        val students = 40
        server = ClassroomServer("Prof", scope, tcpPort = 0, discoveryPort = 0)
        val port = server.start()

        repeat(students) { i ->
            clients += ClassroomClient(
                discovery = { emptyList() },
                parentScope = scope,
                machine = { MachineInfo("PC-%02d".format(i), "aluno", "Linux") },
                retryMillis = 100,
                keepAliveMillis = 500,
                readTimeoutMillis = ClassroomProtocol.READ_TIMEOUT_MILLIS,
            ).also { it.connectTo(TeacherEndpoint("127.0.0.1", port)) }
        }

        withTimeout(30_000) {
            while (server.students.value.count { it.isOnline } < students) delay(50)
        }
        clients.forEach { it.publishCode(code) }

        // Cada aluno manda uma foto a cada 1 s durante 10 s: 400 fotos no total.
        val rounds = 10
        repeat(rounds) {
            clients.forEach { it.publishFrame(png, 640, 480) }
            delay(1_000)
        }

        withTimeout(10_000) {
            while (server.liveWork.work.value.values.count { it.frame != null } < students) delay(50)
        }

        val snapshotStart = System.nanoTime()
        val work = server.liveWork.work.value
        val snapshotMillis = (System.nanoTime() - snapshotStart) / 1_000_000.0

        val online = server.students.value.count { it.isOnline }
        val withFrame = work.values.count { it.frame != null }
        println("CARGA: online=$online com_foto=$withFrame leitura_snapshot_ms=%.3f".format(snapshotMillis))

        assertEquals(students, online, "todos os alunos precisam aparecer online")
        assertEquals(students, withFrame, "toda a turma precisa ter foto no professor")
        assertTrue(snapshotMillis < 50, "ler a lista de presença não pode travar o professor")
    }
}
