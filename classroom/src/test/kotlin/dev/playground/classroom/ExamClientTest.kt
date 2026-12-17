package dev.playground.classroom

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ImageRef
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.ConnectionState
import dev.playground.classroom.student.PendingDelivery
import dev.playground.classroom.student.QuestionImage
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.classroom.teacher.ExamDeliveryStore
import dev.playground.classroom.transport.JsonLineChannel
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.atomic.AtomicLong
import javax.imageio.ImageIO
import kotlin.concurrent.thread
import kotlin.io.path.exists
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
            // Tempo de leitura longo: a conexão não cai no meio, então o comprovante só pode vir da entrega direta do fim.
            keepAliveMillis = 50_000, readTimeoutMillis = 60_000,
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
        withTimeout(10_000) { while (client.exams.value.lastOrNull() == null) delay(20) }
        assertTrue(server.endExam()) // prova sem horário: só termina quando o professor encerra
        withTimeout(10_000) { while (client.exams.value.lastOrNull()?.receipt == null) delay(20) }

        val view = client.exams.value.lastOrNull()!!
        assertNotNull(view.receipt)
        // Caminho direto: aceita no prazo, sem recusa antes e sem queda de conexão (nada de reenvio ao reconectar).
        assertFalse(view.receipt!!.lateByNetwork)
        assertNull(view.refusal)
        assertFalse(view.disconnected)
        assertTrue(Files.walk(dir).anyMatch { it.fileName.toString() == "Main.kt" })
        withTimeout(5_000) { while (!pendingDir.toFile().listFiles().isNullOrEmpty()) delay(20) }

        client.stop()
        server.stop()
        dir.toFile().deleteRecursively()
        pendingDir.toFile().deleteRecursively()
        Unit
    }

    @Test
    fun imagemDoEnunciadoChegaEFicaPronta() = runBlocking {
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 50_000, readTimeoutMillis = 5_000)
        val port = server.start()
        val client = client(port)
        client.start()
        withTimeout(10_000) { while (client.state.value !is ConnectionState.Connected) delay(20) }
        val bytes = png(5)
        val questions = listOf(
            ExamQuestion.Essay("Explique a figura.", imageId = "fig.png"),
            ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")),
        )
        assertTrue(server.startExam("Prova Q", questions, mapOf("fig.png" to bytes), durationMinutes = null))
        withTimeout(10_000) { while (client.exams.value.lastOrNull()?.images?.get("fig.png") !is QuestionImage.Ready) delay(20) }

        val view = client.exams.value.lastOrNull()!!
        assertEquals(listOf("essay", "practical"), view.questions.map { it.kind })
        assertContentEquals(bytes, (view.images.getValue("fig.png") as QuestionImage.Ready).bytes)
        client.stop()
        server.stop()
    }

    /** Review Focus 3: um "professor" falso manda imagem com hash errado e deixa outra sem chegar. */
    @Test
    fun professorFalsoComImagemRuimOuQueNaoChegaViraAvisoEOAppSegue() = runBlocking {
        val good = png(4)
        val exam = ExamInfo(
            id = "falsa",
            title = "Prova falsa",
            questions = listOf(
                ExamQuestionInfo("essay", "Veja.", emptyMap(), ImageRef("hash.png", good.size, "0".repeat(64))),
                ExamQuestionInfo("practical", "Programe.", emptyMap(), ImageRef("sumiu.png", good.size, ExamImageRules.sha256(good))),
            ),
            endsAtMillis = null,
            serverNowMillis = 0L,
        )
        val fake = ServerSocket(0)
        val teacher = thread(isDaemon = true) {
            runCatching {
                val channel = JsonLineChannel(fake.accept())
                channel.receive(StudentMessage.serializer())
                channel.send(TeacherMessage.serializer(), TeacherMessage.Welcome("Falso", ClassroomSettings()))
                channel.send(TeacherMessage.serializer(), TeacherMessage.ExamStarted(exam))
                channel.send(TeacherMessage.serializer(), TeacherMessage.ExamImage("falsa", "hash.png", Base64.getEncoder().encodeToString(good)))
                while (channel.receive(StudentMessage.serializer()) != null) Unit
            }
        }
        val now = AtomicLong(1_000_000L)
        val client = client(fake.localPort, clock = now::get)
        client.start()
        withTimeout(10_000) { while (client.exams.value.lastOrNull()?.images?.get("hash.png") != QuestionImage.Failed) delay(20) }
        assertEquals(QuestionImage.Loading, client.exams.value.lastOrNull()!!.images["sumiu.png"])

        now.addAndGet(30_000L) // 30 s no relógio do aluno sem a segunda imagem chegar
        withTimeout(10_000) { while (client.exams.value.lastOrNull()?.images?.get("sumiu.png") != QuestionImage.Failed) delay(20) }
        assertIs<ConnectionState.Connected>(client.state.value)

        client.stop()
        fake.close()
        teacher.join(5_000)
    }

    /** Achado 2b da revisão final: entrega grande demais sai do tamanho que cabe, chega inteira ao professor e avisa a questão. */
    @Test
    fun entregaGrandeDemaisSaiNoTamanhoQueCabeEAvisaAQuestao() = runBlocking {
        val pendingDir = Files.createTempDirectory("pendentes-grande")
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 50_000, readTimeoutMillis = 60_000)
        val port = server.start()
        val answers = mapOf("questao-1.md" to "Resposta.") + (1..60).associate { "questao-2/Arquivo$it.kt" to "fun a$it() {}" }
        val client = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-09", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
            examAnswers = { answers },
            pendingDir = pendingDir,
        )
        client.start()
        withTimeout(10_000) { while (client.state.value !is ConnectionState.Connected) delay(20) }
        val questions = listOf(ExamQuestion.Essay("Explique."), ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}")))
        assertTrue(server.startExam("Prova G", questions, emptyMap(), durationMinutes = null))
        withTimeout(10_000) { while (client.exams.value.lastOrNull() == null) delay(20) }
        assertTrue(server.endExam())
        withTimeout(10_000) { while (client.exams.value.lastOrNull()?.receipt == null) delay(20) }

        val view = client.exams.value.lastOrNull()!!
        assertEquals(listOf(2), view.oversized)
        assertEquals(0, view.receipt!!.droppedFiles, "o professor recebe tudo que foi enviado, sem cortar nada")
        val delivery = server.exam.runs.value.single().deliveries.getValue("PC-09")
        assertEquals("Resposta.", delivery.files["questao-1.md"])
        assertEquals(50, delivery.files.size)

        client.stop()
        server.stop()
        pendingDir.toFile().deleteRecursively()
        Unit
    }

    @Test
    fun duasProvasAoMesmoTempoCadaFimEntregaSoAsRespostasDela() = runBlocking {
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 50_000, readTimeoutMillis = 60_000)
        val port = server.start()
        val ids = mutableMapOf<String, String>() // título -> id, preenchido quando cada prova chega
        val client = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-11", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
            examAnswers = { id -> mapOf("questao-1.md" to "Resposta de " + ids.entries.first { it.value == id }.key) },
        )
        client.start()
        withTimeout(10_000) { while (client.state.value !is ConnectionState.Connected) delay(20) }
        assertTrue(server.startExam("LDDM", pratica(mapOf("Main.kt" to "a")), emptyMap(), durationMinutes = null))
        assertTrue(server.startExam("PDMII", pratica(mapOf("Main.kt" to "b")), emptyMap(), durationMinutes = null))
        withTimeout(10_000) { while (client.exams.value.size < 2) delay(20) }
        client.exams.value.forEach { ids[it.title] = it.examId }

        assertTrue(server.endExam(ids.getValue("LDDM")))
        withTimeout(10_000) { while (client.exams.value.first().receipt == null) delay(20) }
        val (lddm, pdmii) = client.exams.value
        assertTrue(lddm.ended)
        assertFalse(pdmii.ended, "a outra prova continua aberta")
        assertNull(pdmii.receipt)
        val runs = server.exam.runs.value.associateBy { it.title }
        assertEquals("Resposta de LDDM", runs.getValue("LDDM").deliveries.getValue("PC-11").files["questao-1.md"])
        assertTrue("PC-11" !in runs.getValue("PDMII").deliveries)

        client.submitNow(ids.getValue("PDMII"))
        withTimeout(10_000) { while (client.exams.value.last().receipt == null) delay(20) }
        val pdmiiDelivery = server.exam.runs.value.single { it.title == "PDMII" }.deliveries.getValue("PC-11")
        assertEquals("Resposta de PDMII", pdmiiDelivery.files["questao-1.md"])

        client.stop()
        server.stop()
        Unit
    }

    /** Sem rede, só a prova cujo horário acabou é encerrada e guardada como pendente; a outra segue aberta. */
    @Test
    fun fimLocalSemRedeSoDaProvaQueAcabou() = runBlocking {
        val pendingDir = Files.createTempDirectory("pendentes-duas")
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 50_000, readTimeoutMillis = 60_000)
        val port = server.start()
        val skew = java.util.concurrent.atomic.AtomicLong(0)
        val client = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-12", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
            examAnswers = { id -> mapOf("questao-1.md" to "Resposta de $id") },
            pendingDir = pendingDir,
            clock = { System.currentTimeMillis() + skew.get() },
        )
        client.start()
        withTimeout(10_000) { while (client.state.value !is ConnectionState.Connected) delay(20) }
        assertTrue(server.startExam("LDDM", pratica(mapOf("Main.kt" to "a")), emptyMap(), durationMinutes = 10))
        assertTrue(server.startExam("PDMII", pratica(mapOf("Main.kt" to "b")), emptyMap(), durationMinutes = 60))
        withTimeout(10_000) { while (client.exams.value.size < 2) delay(20) }
        val ids = client.exams.value.associate { it.title to it.examId }

        server.stop()
        withTimeout(10_000) { while (client.state.value is ConnectionState.Connected) delay(20) }
        skew.set(11 * 60_000L) // o relógio do aluno passa do fim da LDDM, não da PDMII
        withTimeout(10_000) { while (PendingDelivery(pendingDir).all().isEmpty()) delay(50) }

        val pending = PendingDelivery(pendingDir).all()
        assertEquals(listOf(ids.getValue("LDDM")), pending.map { it.examId })
        assertEquals(mapOf("questao-1.md" to "Resposta de ${ids.getValue("LDDM")}"), pending.single().files)
        assertTrue(pending.single().lateByNetwork)
        val (lddm, pdmii) = client.exams.value
        assertTrue(lddm.ended)
        assertFalse(pdmii.ended, "a PDMII ainda tem tempo")
        client.stop()
        pendingDir.toFile().deleteRecursively()
        Unit
    }

    /** Aluno que recebeu a prova [title] e fechou o app (o cliente para) antes do fim. */
    private suspend fun studentLeftDuringExam(server: ClassroomServer, port: Int, title: String): String {
        val first = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-10", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
        )
        first.start()
        withTimeout(10_000) { while (first.state.value !is ConnectionState.Connected) delay(20) }
        assertTrue(server.startExam(title, pratica(mapOf("Main.kt" to "fun main() {}")), emptyMap(), durationMinutes = null))
        withTimeout(10_000) { while (first.exams.value.lastOrNull() == null) delay(20) }
        first.stop()
        return first.exams.value.lastOrNull()!!.examId
    }

    /** Achado 3 da revisão final: o app reabre depois do fim, sem a prova na memória, e ainda entrega (atrasada por rede). */
    @Test
    fun appQueReabreDepoisDoFimEntregaAsPastasGuardadasComoAtrasada() = runBlocking {
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 50_000, readTimeoutMillis = 60_000)
        val port = server.start()
        val examId = studentLeftDuringExam(server, port, "Prova R")
        assertTrue(server.endExam())

        val asked = mutableListOf<String>()
        val reopened = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-10", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
            endedExamAnswers = { id -> asked += id; mapOf("questao-1/Main.kt" to "fun main() { println(1) }") },
        )
        reopened.start()
        withTimeout(10_000) { while (server.exam.runs.value.single().deliveries["PC-10"] == null) delay(20) }

        val delivery = server.exam.runs.value.single().deliveries.getValue("PC-10")
        assertTrue(delivery.lateByNetwork)
        assertEquals(mapOf("questao-1/Main.kt" to "fun main() { println(1) }"), delivery.files)
        assertEquals(listOf(examId), asked)
        assertTrue(reopened.exams.value.isEmpty(), "sem a prova na memória, a tela não volta a mostrar a prova")
        reopened.stop()
        server.stop()
    }

    /** Achado 3 da revisão final: pendência reenviada no começo da sessão chegou atrasada pela rede, por definição. */
    @Test
    fun pendenciaReenviadaAoReconectarVaiMarcadaComoAtrasadaPorRede() = runBlocking {
        val pendingDir = Files.createTempDirectory("pendentes-reenvio")
        val server = ClassroomServer("Prof", parent, tcpPort = 0, discoveryPort = 0, keepAliveMillis = 50_000, readTimeoutMillis = 60_000)
        val port = server.start()
        val examId = studentLeftDuringExam(server, port, "Prova P")
        // "Entregar agora" sem conexão: a pendência foi guardada sem a marca de atraso.
        PendingDelivery(pendingDir).save(examId, mapOf("questao-1/Main.kt" to "fun main() {}"), submittedAtMillis = 1L, lateByNetwork = false)
        assertTrue(server.endExam())

        val reopened = ClassroomClient(
            discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
            parentScope = parent,
            machine = { MachineInfo("PC-10", "aluno", "Linux") },
            retryMillis = 10,
            keepAliveMillis = 50_000,
            pendingDir = pendingDir,
        )
        reopened.start()
        withTimeout(10_000) { while (server.exam.runs.value.single().deliveries["PC-10"] == null) delay(20) }

        assertTrue(server.exam.runs.value.single().deliveries.getValue("PC-10").lateByNetwork)
        withTimeout(5_000) { while (!pendingDir.toFile().listFiles().isNullOrEmpty()) delay(20) }
        reopened.stop()
        server.stop()
        pendingDir.toFile().deleteRecursively()
        Unit
    }

    private fun client(port: Int, clock: () -> Long = System::currentTimeMillis) = ClassroomClient(
        discovery = { listOf(TeacherEndpoint("127.0.0.1", port, "Prof")) },
        parentScope = parent,
        machine = { MachineInfo("PC-08", "aluno", "Linux") },
        retryMillis = 10,
        keepAliveMillis = 50_000,
        clock = clock,
    )

    private fun png(side: Int): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(side, side, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()
}
