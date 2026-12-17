package dev.playground.classroom.student

import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ExamImageRules
import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.ImageRef
import dev.playground.classroom.protocol.TeacherMessage
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamTrackerTest {
    private var local = 50_000_000L
    private val tracker = ExamTracker { local }
    private val info = ExamInfo(
        id = "p1",
        title = "Prova 1",
        questions = listOf(ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "x"), image = null)),
        endsAtMillis = 900_000L,
        serverNowMillis = 100_000L,
    )

    @Test
    fun tempQueFaltaSegueOProfessorMesmoComRelogioLocalDiferente() {
        tracker.started(info) // professor: agora 100 s, fim 900 s; o aluno recebeu neste instante
        local += 200_000L // 200 s depois, no relógio local do aluno
        assertEquals(600_000L, tracker.remainingMillis("p1"))
    }

    @Test
    fun prorrogacaoMudaOFimNoRelogioDoProfessor() {
        tracker.started(info)
        tracker.extended("p1", endsAtMillis = 1_200_000L, serverNowMillis = 100_000L)
        assertEquals(1_100_000L, tracker.remainingMillis("p1"))
    }

    @Test
    fun semHorarioNaoHaRestante() {
        tracker.started(info.copy(endsAtMillis = null))
        assertNull(tracker.remainingMillis("p1"))
    }

    @Test
    fun encerradaFicaMarcadaEFicaComOTempoZerado() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        assertTrue(tracker.views.value.last().ended)
    }

    @Test
    fun comprovanteEMotivoDeRecusaFicamNaProvaCerta() {
        tracker.started(info)
        tracker.receipt(TeacherMessage.ExamReceipt("p1", 1L, 1, "ABC234", 0, false))
        assertEquals("ABC234", tracker.views.value.last().receipt!!.code)
        tracker.refused("outra", "Entrega de outra prova.") // de outra prova: ignorado
        assertNull(tracker.views.value.last().refusal)
    }

    @Test
    fun entregaDepoisDoFimDeveSerMarcadaComoAtrasadaPorRede() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        assertFalse(tracker.lateForEnd("p1")) // encerrada ao vivo, sem falha de rede
        tracker.markDisconnected()
        assertTrue(tracker.lateForEnd("p1")) // perdeu a conexão durante a prova
    }

    @Test
    fun sumirDoRelogioEMarcarFimLocalContaComoAtrasada() {
        tracker.started(info)
        local += 800_000L // quase 900 s: o aluno perdeu a conexão
        tracker.markDisconnected()
        local += 200_000L
        assertEquals(0L, tracker.remainingMillis("p1"))
        assertTrue(tracker.lateForEnd("p1"))
    }

    @Test
    fun tempoDeProvaSemHorarioContaDesdeOInicioDoProfessor() {
        tracker.started(info.copy(endsAtMillis = null, serverNowMillis = 100_000L)) // professor começou em 100 s
        local += 90_000L
        assertEquals(90_000L, tracker.elapsedMillis("p1"))
    }

    @Test
    fun reconectarNaProvaNaoApagaOComprovanteJaRecebido() {
        tracker.started(info)
        tracker.receipt(TeacherMessage.ExamReceipt("p1", 1L, 1, "ABC234", 0, false))
        tracker.started(info) // professor manda a prova de novo ao reconectar
        assertEquals("ABC234", tracker.views.value.last().receipt!!.code)
    }

    @Test
    fun questoesChegamComOProjetoLimpoDeNovoNoAluno() {
        val questions = listOf(
            ExamQuestionInfo("essay", "Explique.", emptyMap(), image = null),
            ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "x", "../fora.kt" to "y"), image = null),
        )
        tracker.started(info.copy(questions = questions))
        val view = tracker.views.value.last()
        assertEquals(listOf("essay", "practical"), view.questions.map { it.kind })
        assertEquals(listOf("Explique.", "Programe."), view.questions.map { it.statement })
        assertEquals(mapOf("Main.kt" to "x"), view.questions[1].project)
        assertTrue(view.images.isEmpty())
    }

    // --- Imagens dos enunciados (Review Focus 3: professor falso manda imagem ruim) ---

    private val good = png(4)
    private val other = png(6)

    private val outra = info.copy(id = "p2", title = "Prova 2", endsAtMillis = 3_700_000L)

    private fun receiptOf(examId: String) =
        TeacherMessage.ExamReceipt(examId, receivedAtMillis = 1L, fileCount = 1, code = "ABC234", droppedFiles = 0, lateByNetwork = false)

    @Test
    fun duasProvasConvivemNaOrdemEmQueChegaram() {
        tracker.started(info)
        tracker.started(outra)
        assertEquals(listOf("p1", "p2"), tracker.views.value.map { it.examId })
        assertEquals(800_000L, tracker.remainingMillis("p1"))
        assertEquals(3_600_000L, tracker.remainingMillis("p2"))
    }

    @Test
    fun mensagemDeUmaProvaNaoMexeNaOutra() {
        tracker.started(info)
        tracker.started(outra)
        tracker.extended("p2", endsAtMillis = 4_000_000L, serverNowMillis = 100_000L)
        tracker.ended("p1", serverNowMillis = 100_000L)
        tracker.receipt(receiptOf("p1"))
        tracker.refused("p2", "Recusada")
        val (p1, p2) = tracker.views.value
        assertTrue(p1.ended)
        assertEquals("ABC234", p1.receipt?.code)
        assertNull(p1.refusal)
        assertFalse(p2.ended)
        assertNull(p2.receipt)
        assertEquals("Recusada", p2.refusal)
        assertEquals(900_000L, p1.endsAtMillis)
        assertEquals(4_000_000L, p2.endsAtMillis)
    }

    @Test
    fun encerradaEEntregueSaiQuandoOutraComeca() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        tracker.receipt(receiptOf("p1"))
        tracker.started(outra)
        assertEquals(listOf("p2"), tracker.views.value.map { it.examId })
    }

    @Test
    fun encerradaERecusadaSaiQuandoOutraComeca() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        tracker.refused("p1", "A prova já terminou.")
        tracker.started(outra)
        assertEquals(listOf("p2"), tracker.views.value.map { it.examId })
    }

    @Test
    fun encerradaSemComprovanteFicaQuandoOutraComeca() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        tracker.started(outra)
        assertEquals(listOf("p1", "p2"), tracker.views.value.map { it.examId })
    }

    @Test
    fun reconexaoDeUmaProvaNaoDuplicaNemMudaAOrdem() {
        tracker.started(info)
        tracker.started(outra)
        tracker.started(info)
        assertEquals(listOf("p1", "p2"), tracker.views.value.map { it.examId })
    }

    @Test
    fun reconexaoNaoZeraOTempoDeProvaSemHorario() {
        tracker.started(info.copy(endsAtMillis = null))
        local += 60_000L
        tracker.started(info.copy(endsAtMillis = null, serverNowMillis = 160_000L))
        assertEquals(60_000L, tracker.elapsedMillis("p1"))
    }

    @Test
    fun prazoDasImagensEhPorProva() {
        tracker.started(withImages(ref("a.png", good)))
        local += 20_000L
        tracker.started(withImages(ref("a.png", good)).copy(id = "p2"))
        local += 10_000L // 30 s para p1, 10 s para p2
        tracker.imageTimedOut("p1")
        tracker.imageTimedOut("p2")
        assertEquals(QuestionImage.Failed, tracker.view("p1")!!.images["a.png"])
        assertEquals(QuestionImage.Loading, tracker.view("p2")!!.images["a.png"])
    }

    @Test
    fun quedaMarcaTodasAsProvas() {
        tracker.started(info)
        tracker.started(outra)
        tracker.markDisconnected()
        assertTrue(tracker.lateForEnd("p1"))
        assertTrue(tracker.lateForEnd("p2"))
    }

    private fun ref(id: String, bytes: ByteArray) = ImageRef(id, bytes.size, ExamImageRules.sha256(bytes))

    private fun withImages(vararg refs: ImageRef) = info.copy(
        questions = refs.map { ExamQuestionInfo("essay", "Veja a figura.", emptyMap(), it) } +
            ExamQuestionInfo("practical", "Programe.", emptyMap(), image = null),
    )

    private fun base64(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)

    private fun imageState(id: String) = tracker.views.value.last().images[id]

    @Test
    fun imagensCitadasComecamCarregando() {
        tracker.started(withImages(ref("a.png", good), ref("b.png", other)))
        assertEquals(mapOf("a.png" to QuestionImage.Loading, "b.png" to QuestionImage.Loading), tracker.views.value.last().images)
    }

    @Test
    fun imagemBoaFicaPronta() {
        tracker.started(withImages(ref("a.png", good)))
        tracker.image("p1", "a.png", base64(good))
        val ready = assertIs<QuestionImage.Ready>(imageState("a.png"))
        assertContentEquals(good, ready.bytes)
    }

    @Test
    fun shaErradoFalha() {
        tracker.started(withImages(ImageRef("a.png", good.size, ExamImageRules.sha256(other))))
        tracker.image("p1", "a.png", base64(good))
        assertEquals(QuestionImage.Failed, imageState("a.png"))
    }

    @Test
    fun base64InvalidoFalha() {
        tracker.started(withImages(ref("a.png", good)))
        tracker.image("p1", "a.png", "isto não é base64!!")
        assertEquals(QuestionImage.Failed, imageState("a.png"))
    }

    @Test
    fun tamanhoDiferenteDoAnunciadoFalha() {
        tracker.started(withImages(ImageRef("a.png", good.size + 1, ExamImageRules.sha256(good))))
        tracker.image("p1", "a.png", base64(good))
        assertEquals(QuestionImage.Failed, imageState("a.png"))
    }

    @Test
    fun imagemDe600KbFalhaMesmoComShaCerto() {
        val huge = good + ByteArray(600 * 1024 - good.size) // PNG válido no começo, mas passa do limite
        tracker.started(withImages(ref("a.png", huge)))
        tracker.image("p1", "a.png", base64(huge))
        assertEquals(QuestionImage.Failed, imageState("a.png"))
    }

    @Test
    fun bytesQueNaoSaoImagemFalham() {
        val text = "não sou imagem".toByteArray()
        tracker.started(withImages(ref("a.png", text)))
        tracker.image("p1", "a.png", base64(text))
        assertEquals(QuestionImage.Failed, imageState("a.png"))
    }

    @Test
    fun idDesconhecidoEOutraProvaSaoIgnorados() {
        tracker.started(withImages(ref("a.png", good)))
        tracker.image("p1", "intrusa.png", base64(good))
        tracker.image("outra", "a.png", base64(good))
        assertEquals(mapOf("a.png" to QuestionImage.Loading), tracker.views.value.last().images)
    }

    @Test
    fun novoExamStartedDaMesmaProvaMantemAsProntas() {
        tracker.started(withImages(ref("a.png", good)))
        tracker.image("p1", "a.png", base64(good))
        tracker.started(withImages(ref("a.png", good), ref("b.png", other))) // reconexão
        assertIs<QuestionImage.Ready>(imageState("a.png"))
        assertEquals(QuestionImage.Loading, imageState("b.png"))
    }

    @Test
    fun outraProvaComecaComAsImagensDoZero() {
        tracker.started(withImages(ref("a.png", good)))
        tracker.image("p1", "a.png", base64(good))
        tracker.started(withImages(ref("a.png", good)).copy(id = "p2"))
        assertEquals(QuestionImage.Loading, imageState("a.png"))
    }

    @Test
    fun imagemQueNaoChegaEm30SegundosFalha() {
        tracker.started(withImages(ref("a.png", good), ref("b.png", other)))
        tracker.image("p1", "a.png", base64(good))
        local += 29_999L
        tracker.imageTimedOut("p1")
        assertEquals(QuestionImage.Loading, imageState("b.png"))
        local += 1L
        tracker.imageTimedOut("outra") // de outra prova: nada muda
        assertEquals(QuestionImage.Loading, imageState("b.png"))
        tracker.imageTimedOut("p1")
        assertEquals(QuestionImage.Failed, imageState("b.png"))
        assertIs<QuestionImage.Ready>(imageState("a.png"))
    }

    @Test
    fun prazoDaImagemRecomecaNoNovoExamStarted() {
        tracker.started(withImages(ref("a.png", good)))
        local += 25_000L
        tracker.started(withImages(ref("a.png", good))) // reconexão: o professor manda as imagens de novo
        local += 10_000L // 35 s desde o primeiro, 10 s desde o segundo
        tracker.imageTimedOut("p1")
        assertEquals(QuestionImage.Loading, imageState("a.png"))
    }

    @Test
    fun imagemQueFalhouTentaDeNovoNaReconexao() {
        tracker.started(withImages(ref("a.png", good)))
        tracker.image("p1", "a.png", "ruim")
        tracker.started(withImages(ref("a.png", good)))
        assertEquals(QuestionImage.Loading, imageState("a.png"))
        tracker.image("p1", "a.png", base64(good))
        assertIs<QuestionImage.Ready>(imageState("a.png"))
    }

    /** Achado 1 da revisão final: um "professor" da rede manda 1000 questões; o aluno fica só com o que a prova permite. */
    @Test
    fun milQuestoesDaRedeViramNoMaximoDuasDeCadaTipo() {
        val questions = (1..1000).map { n ->
            val kind = if (n % 2 == 0) ExamQuestionInfo.ESSAY else ExamQuestionInfo.PRACTICAL
            ExamQuestionInfo(kind, "Questão $n", mapOf("Main.kt" to "x"), image = null)
        }
        tracker.started(info.copy(questions = questions))

        val kept = tracker.views.value.last().questions
        assertEquals(listOf("Questão 1", "Questão 2", "Questão 3", "Questão 4"), kept.map { it.statement })
        assertEquals(2, kept.count { it.kind == ExamQuestionInfo.ESSAY })
        assertEquals(2, kept.count { it.kind == ExamQuestionInfo.PRACTICAL })
    }

    @Test
    fun questaoDeTipoDesconhecidoEDescartada() {
        val questions = listOf(
            ExamQuestionInfo("video", "Grave um vídeo.", emptyMap(), image = null),
            ExamQuestionInfo(ExamQuestionInfo.ESSAY, "Explique.", emptyMap(), image = null),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Programe.", mapOf("Main.kt" to "x"), image = null),
        )
        tracker.started(info.copy(questions = questions))

        assertEquals(listOf(ExamQuestionInfo.ESSAY, ExamQuestionInfo.PRACTICAL), tracker.views.value.last().questions.map { it.kind })
    }

    @Test
    fun projetosSomadosComAsRespostasNaoPassamDoLimiteDeArquivosDaEntrega() {
        val big = (1..60).associate { "Arquivo$it.kt" to "x" }
        val questions = listOf(
            ExamQuestionInfo(ExamQuestionInfo.ESSAY, "Explique.", emptyMap(), image = null),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Programe A.", big, image = null),
            ExamQuestionInfo(ExamQuestionInfo.PRACTICAL, "Programe B.", big, image = null),
        )
        tracker.started(info.copy(questions = questions))

        val kept = tracker.views.value.last().questions
        assertEquals(questions.size, kept.size)
        // A entrega leva um questao-N.md por dissertativa e os arquivos de cada prática (uma prática vazia ganha Main.kt).
        val deliveryFiles = kept.sumOf { if (it.kind == ExamQuestionInfo.ESSAY) 1 else maxOf(1, it.project.size) }
        assertEquals(AssignmentRules.MAX_FILES, deliveryFiles)
        assertTrue(kept[2].project.isNotEmpty(), "a segunda prática ainda recebe arquivos")
    }

    private fun png(side: Int): ByteArray = ByteArrayOutputStream().also {
        ImageIO.write(BufferedImage(side, side, BufferedImage.TYPE_INT_RGB), "png", it)
    }.toByteArray()
}
