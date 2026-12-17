package dev.playground.classroom

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.ReceiptCode
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.StudentStatus
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamDeliveryStore
import dev.playground.classroom.teacher.ExamImageStore
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.ExamTemplateStore
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.Socket
import java.nio.file.Files
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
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

        assertTrue(server.startExam("Prova 1", pratica(mapOf("Main.kt" to "fun main() {}")), emptyMap(), durationMinutes = 10))
        val started = channel.awaitMessage<TeacherMessage.ExamStarted>()
        assertEquals("Prova 1", started.exam.title)
        assertEquals(mapOf("Main.kt" to "fun main() {}"), started.exam.questions.single().project)
        socket.close()
    }

    @Test
    fun alunoRecebeAsQuestoesEDepoisUmaMensagemPorImagemComOShaCerto() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-01"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        val first = png(4)
        val second = png(6)
        val questions = listOf(
            ExamQuestion.Essay("Explique a figura.", imageId = "a.png"),
            ExamQuestion.Essay("Compare."),
            ExamQuestion.Practical("Programe a tela.", imageId = "b.png", project = mapOf("Main.kt" to "fun main() {}")),
        )

        assertTrue(server.startExam("Prova Q", questions, mapOf("a.png" to first, "b.png" to second), durationMinutes = 10))
        val started = channel.awaitMessage<TeacherMessage.ExamStarted>()
        assertEquals(listOf("essay", "essay", "practical"), started.exam.questions.map { it.kind })
        assertEquals("a.png", started.exam.questions[0].image?.id)
        assertNull(started.exam.questions[1].image)
        assertEquals(ExamImageRules.sha256(second), started.exam.questions[2].image?.sha256)
        assertEquals(second.size, started.exam.questions[2].image?.bytes)

        // As imagens vêm logo depois do ExamStarted, uma por mensagem.
        val images = List(2) { assertIs<TeacherMessage.ExamImage>(channel.receive(TeacherMessage.serializer())) }
        assertEquals(listOf("a.png", "b.png"), images.map { it.imageId })
        assertTrue(images.all { it.examId == started.exam.id })
        assertEquals(ExamImageRules.sha256(first), ExamImageRules.sha256(Base64.getDecoder().decode(images[0].base64)))
        assertEquals(ExamImageRules.sha256(second), ExamImageRules.sha256(Base64.getDecoder().decode(images[1].base64)))
        socket.close()
    }

    @Test
    fun reconexaoRecebeAsImagensDeNovoMesmoDepoisDeApagarAProvaCadastrada() = runBlocking {
        val images = ExamImageStore(dir.resolve("imagens"))
        val templates = ExamTemplateStore(dir.resolve("provas.json"), images)
        val bytes = png(5)
        val imageId = images.put(bytes).getOrThrow()
        val template = templates.add(
            "Prova cadastrada",
            listOf(
                ExamQuestion.Essay("Explique.", imageId = imageId),
                ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
            ),
            durationMinutes = 30,
        ).getOrThrow()
        val loaded = template.questions.mapNotNull { it.imageId }.associateWith { images.read(it)!! }
        assertTrue(server.startExam(template.title, template.questions, loaded, template.durationMinutes))

        val (first, firstChannel) = connect("PC")
        firstChannel.send(StudentMessage.serializer(), hello("PC-09"))
        firstChannel.awaitMessage<TeacherMessage.ExamStarted>()
        assertIs<TeacherMessage.ExamImage>(firstChannel.receive(TeacherMessage.serializer()))
        first.close()

        // O professor apaga a prova cadastrada durante a aplicação: a imagem some do disco.
        templates.remove(template.id).getOrThrow()
        assertNull(images.read(imageId))

        val (second, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-09"))
        channel.awaitMessage<TeacherMessage.ExamStarted>()
        val image = assertIs<TeacherMessage.ExamImage>(channel.receive(TeacherMessage.serializer()))
        assertEquals(imageId, image.imageId)
        assertEquals(ExamImageRules.sha256(bytes), ExamImageRules.sha256(Base64.getDecoder().decode(image.base64)))
        second.close()
    }

    @Test
    fun alunoComProtocoloAntigoEhRecusadoComAvisoParaAtualizar() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(
            StudentMessage.serializer(),
            StudentMessage.Hello(ClassroomProtocol.VERSION - 1, MachineInfo("PC-V1", "aluno", "Windows"), StudentStatus()),
        )
        val rejected = assertIs<TeacherMessage.Rejected>(channel.receive(TeacherMessage.serializer()))
        assertEquals("Versões diferentes do playground e do app do professor. Atualize os dois.", rejected.reason)
        assertTrue(server.students.value.none { it.id == "PC-V1" })
        socket.close()
    }

    @Test
    fun entregaVaiParaODiscoEComprovanteTemOMesmoCodigo() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-01"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        server.startExam("Prova 1", pratica(mapOf("Main.kt" to "fun main() {}")), emptyMap(), durationMinutes = 10)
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
    fun entregaAutomaticaLogoDepoisDoEncerramentoRecebeComprovante() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-04"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        assertTrue(server.startExam("Prova 1", pratica(mapOf("Main.kt" to "fun main() {}")), emptyMap(), durationMinutes = null))
        val examId = channel.awaitMessage<TeacherMessage.ExamStarted>().exam.id

        assertTrue(server.endExam(examId))
        assertEquals(examId, channel.awaitMessage<TeacherMessage.ExamEnded>().examId)
        // O aluno não caiu: entrega do fim sem a marca de atraso por rede, como faz o ClassroomClient.
        val answer = mapOf("Main.kt" to "fun main() { println(\"fim\") }")
        channel.send(StudentMessage.serializer(), StudentMessage.ExamSubmission(examId, answer, submittedAtMillis = 1L, lateByNetwork = false))
        val reply = generateSequence { channel.receive(TeacherMessage.serializer()) }
            .first { it is TeacherMessage.ExamReceipt || it is TeacherMessage.ExamRefused }
        val receipt = assertIs<TeacherMessage.ExamReceipt>(reply, "entrega do fim recusada: $reply")
        assertEquals(ReceiptCode.of(answer), receipt.code)
        assertFalse(receipt.lateByNetwork)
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

        assertTrue(server.startExam("Prova A", pratica(mapOf("Main.kt" to "a")), emptyMap(), 10, ExamTarget.Semester("s1")))
        assertTrue(server.startExam("Prova B", pratica(mapOf("Main.kt" to "b")), emptyMap(), 10, ExamTarget.Semester("s3")))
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

        val questions = listOf(ExamQuestion.Practical("Programe.", imageId = "s2.png", project = mapOf("Main.kt" to "s2")))
        assertTrue(server.startExam("Prova S2", questions, mapOf("s2.png" to png(3)), 10, ExamTarget.Semester("s2")))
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
        // A imagem vem logo depois, também na escolha de semestre.
        assertEquals("s2.png", assertIs<TeacherMessage.ExamImage>(channel.receive(TeacherMessage.serializer())).imageId)
        socket.close()
    }

    @Test
    fun alunoJaEmProvaQueEscolheOSemestreNaoRecebeAProvaDeNovo() = runBlocking {
        assertTrue(server.startExam("Prova livre", pratica(mapOf("Main.kt" to "x")), emptyMap(), 10))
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

    @Test
    fun alunoEmProvaRecebeAOutraQueComecaDepois() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-04"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        assertTrue(server.startExam("LDDM", pratica(mapOf("Main.kt" to "a")), emptyMap(), 30))
        assertEquals("LDDM", channel.awaitMessage<TeacherMessage.ExamStarted>().exam.title)
        assertTrue(server.startExam("PDMII", pratica(mapOf("Main.kt" to "b")), emptyMap(), 60))
        assertEquals("PDMII", channel.awaitMessage<TeacherMessage.ExamStarted>().exam.title)
        socket.close()
    }

    @Test
    fun reconexaoRecebeAsDuasProvasAbertasUmaVezCada() = runBlocking {
        assertTrue(server.startExam("LDDM", pratica(mapOf("Main.kt" to "a")), emptyMap(), 30))
        assertTrue(server.startExam("PDMII", pratica(mapOf("Main.kt" to "b")), emptyMap(), 60))
        val (first, firstChannel) = connect("PC")
        firstChannel.send(StudentMessage.serializer(), hello("PC-05"))
        firstChannel.awaitMessage<TeacherMessage.ExamStarted>()
        firstChannel.awaitMessage<TeacherMessage.ExamStarted>()
        first.close()

        val (second, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-05"))
        val seen = mutableListOf<String>()
        while (seen.size < 2) seen += channel.awaitMessage<TeacherMessage.ExamStarted>().exam.title
        // Marca de controle depois das duas: nenhuma terceira (repetida) pode vir antes dela.
        server.sendAnnouncement("controle", to = "PC-05")
        loop@ while (true) {
            when (val m = channel.receive(TeacherMessage.serializer()) ?: error("conexão fechada")) {
                is TeacherMessage.ExamStarted -> seen += m.exam.title
                is TeacherMessage.AnnouncementSent -> break@loop
                else -> Unit
            }
        }
        assertEquals(listOf("LDDM", "PDMII"), seen)
        second.close()
    }

    @Test
    fun mesmaProvaAplicadaDuasVezesChegaUmaVez() = runBlocking {
        val (socket, channel) = connect("PC")
        channel.send(StudentMessage.serializer(), hello("PC-06"))
        channel.awaitMessage<TeacherMessage.Welcome>()
        assertTrue(server.startExam("LDDM", pratica(mapOf("Main.kt" to "a")), emptyMap(), 30))
        assertFalse(server.startExam("LDDM", pratica(mapOf("Main.kt" to "a")), emptyMap(), 30), "clique duplo não abre outra")
        server.sendAnnouncement("controle", to = "PC-06")
        val seen = mutableListOf<String>()
        loop@ while (true) {
            when (val m = channel.receive(TeacherMessage.serializer()) ?: error("conexão fechada")) {
                is TeacherMessage.ExamStarted -> seen += m.exam.id
                is TeacherMessage.AnnouncementSent -> break@loop
                else -> Unit
            }
        }
        assertEquals(1, seen.size)
        socket.close()
    }

    private fun pratica(files: Map<String, String>) = listOf(ExamQuestion.Practical("Veja os arquivos do projeto.", project = files))

    private fun png(side: Int): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(side, side, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()

    private fun hello(name: String) = StudentMessage.Hello(
        ClassroomProtocol.VERSION, MachineInfo(name, "aluno", "Linux"), StudentStatus(),
    )
}
