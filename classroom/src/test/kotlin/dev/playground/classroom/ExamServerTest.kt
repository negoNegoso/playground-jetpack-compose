package dev.playground.classroom

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.ReceiptCode
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamDeliveryStore
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.net.Socket
import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Prova na rede, de ponta a ponta: começa, recebe a entrega, grava no disco e devolve o comprovante. */
class ExamServerTest {
    private val parent = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })
    private lateinit var dir: java.nio.file.Path
    private lateinit var server: ClassroomServer
    private var port = 0

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("entregas-servidor")
        server = ClassroomServer(
            "Prof", parent, tcpPort = 0, discoveryPort = 0,
            keepAliveMillis = 50_000, readTimeoutMillis = 5_000,
            deliveries = ExamDeliveryStore(dir),
        )
        port = server.start()
    }

    @AfterTest
    fun tearDown() {
        server.stop()
        dir.toFile().deleteRecursively()
    }

    /** Lê mensagens até achar a do tipo [T]. O socket tem tempo limite, então nada trava para sempre. */
    private inline fun <reified T : TeacherMessage> JsonLineChannel.awaitMessage(): T {
        while (true) {
            val message = receive(TeacherMessage.serializer()) ?: error("conexão fechada antes de ${T::class.simpleName}")
            if (message is T) return message
        }
    }

    private fun connect(name: String): Pair<Socket, JsonLineChannel> {
        val socket = Socket("127.0.0.1", port).apply { soTimeout = 5_000 }
        return socket to JsonLineChannel(socket)
    }

    @Test
    fun alunoRecebeAProvaQuandoElaComeca() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-01"))
        channel.awaitMessage<TeacherMessage.Welcome>()

        assertTrue(server.startExam("Prova 1", mapOf("Main.kt" to "fun main() {}"), durationMinutes = 10))
        val started = channel.awaitMessage<TeacherMessage.ExamStarted>()
        assertEquals("Prova 1", started.exam.title)
        assertEquals(mapOf("Main.kt" to "fun main() {}"), started.exam.files)
        socket.close()
    }

    @Test
    fun entregaVaiParaODiscoEComprovanteTemOMesmoCodigo() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-01"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        server.startExam("Prova 1", mapOf("Main.kt" to "fun main() {}"), durationMinutes = 10)
        val examId = channel.awaitMessage<TeacherMessage.ExamStarted>().exam.id

        val answer = mapOf("Main.kt" to "fun main() { println() }")
        channel.send(StudentMessage.serializer(), StudentMessage.ExamSubmission(examId, answer, submittedAtMillis = 1L, lateByNetwork = false))
        val receipt = channel.awaitMessage<TeacherMessage.ExamReceipt>()

        assertEquals(ReceiptCode.of(answer), receipt.code)
        assertEquals(1, receipt.fileCount)
        assertTrue(Files.walk(dir).anyMatch { it.fileName.toString() == "Main.kt" && it.readText() == "fun main() { println() }" })
        socket.close()
    }

    @Test
    fun entregaSemProvaRodandoEhRecusadaSemDerrubarAConexao() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-02"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        channel.send(StudentMessage.serializer(), StudentMessage.ExamSubmission("nenhuma", mapOf("Main.kt" to "x"), 1L, false))
        assertIs<TeacherMessage.ExamRefused>(channel.awaitMessage<TeacherMessage.ExamRefused>())
        assertTrue(!dir.resolve("PC-02").exists())
        socket.close()
    }

    @Test
    fun duasProvasParaSemestresDiferentesChegamSoASuaPorAluno() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), StudentMessage.Hello(
            ClassroomProtocol.VERSION, MachineInfo("PC-01", "aluno", "Linux"), StudentStatus(), semesterId = "s1",
        ))
        channel.awaitMessage<TeacherMessage.Welcome>()

        assertTrue(server.startExam("Prova A", mapOf("Main.kt" to "a"), 10, dev.playground.classroom.teacher.ExamTarget.Semester("s1")))
        assertTrue(server.startExam("Prova B", mapOf("Main.kt" to "b"), 10, dev.playground.classroom.teacher.ExamTarget.Semester("s3")))
        assertEquals("Prova A", channel.awaitMessage<TeacherMessage.ExamStarted>().exam.title)

        // Marca de controle: tudo que chegou antes dela é o que o aluno recebeu.
        server.sendAnnouncement("controle", to = "PC-01")
        val seen = mutableListOf<String>()
        while (true) {
            when (val m = channel.receive(TeacherMessage.serializer()) ?: error("conexão fechada")) {
                is TeacherMessage.ExamStarted -> seen += m.exam.title
                is TeacherMessage.AnnouncementSent -> break
                else -> Unit
            }
        }
        assertTrue(seen.isEmpty(), "aluno do semestre s1 recebeu outra prova: $seen")
        socket.close()
    }

    @Test
    fun alunoQueEscolheOSemestreDepoisDeConectarEntraNaProvaDele() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-02"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        // O Welcome sai antes de a sessão ficar visível: espera o aluno aparecer, senão o aviso abaixo se perde.
        kotlinx.coroutines.withTimeout(5_000) { server.students.first { list -> list.any { it.id == "PC-02" } } }

        assertTrue(server.startExam("Prova S2", mapOf("Main.kt" to "s2"), 10, dev.playground.classroom.teacher.ExamTarget.Semester("s2")))
        // Sem semestre escolhido, a prova do semestre não chega a ele.
        server.sendAnnouncement("antes", to = "PC-02")
        loop@ while (true) {
            when (channel.receive(TeacherMessage.serializer()) ?: error("conexão fechada")) {
                is TeacherMessage.AnnouncementSent -> break@loop
                is TeacherMessage.ExamStarted -> error("prova chegou antes da escolha")
                else -> Unit
            }
        }

        channel.send(StudentMessage.serializer(), StudentMessage.SemesterChosen("s2"))
        assertEquals("Prova S2", channel.awaitMessage<TeacherMessage.ExamStarted>().exam.title)
        socket.close()
    }

    @Test
    fun alunoJaEmProvaQueEscolheOSemestreNaoRecebeAProvaDeNovo() = runBlocking {
        assertTrue(server.startExam("Prova livre", mapOf("Main.kt" to "x"), 10))
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-03"))
        assertEquals("Prova livre", channel.awaitMessage<TeacherMessage.ExamStarted>().exam.title)

        channel.send(StudentMessage.serializer(), StudentMessage.SemesterChosen("s1"))
        // Espera o servidor registrar a escolha: só então a marca de controle vale.
        kotlinx.coroutines.withTimeout(5_000) {
            while (server.students.value.firstOrNull { it.id == "PC-03" }?.semesterId != "s1") kotlinx.coroutines.delay(10)
        }
        server.sendAnnouncement("controle", to = "PC-03")
        val seen = mutableListOf<String>()
        loop@ while (true) {
            when (val m = channel.receive(TeacherMessage.serializer()) ?: error("conexão fechada")) {
                is TeacherMessage.ExamStarted -> seen += m.exam.title
                is TeacherMessage.AnnouncementSent -> break@loop
                else -> Unit
            }
        }
        assertTrue(seen.isEmpty(), "prova reenviada depois da escolha de semestre: $seen")
        socket.close()
    }

    private fun hello(name: String) = StudentMessage.Hello(
        ClassroomProtocol.VERSION, MachineInfo(name, "aluno", "Linux"), StudentStatus(),
    )
}
