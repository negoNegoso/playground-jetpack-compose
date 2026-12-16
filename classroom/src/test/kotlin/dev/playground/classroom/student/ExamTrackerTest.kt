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
        assertEquals(600_000L, tracker.remainingMillis())
    }

    @Test
    fun prorrogacaoMudaOFimNoRelogioDoProfessor() {
        tracker.started(info)
        tracker.extended("p1", endsAtMillis = 1_200_000L, serverNowMillis = 100_000L)
        assertEquals(1_100_000L, tracker.remainingMillis())
    }

    @Test
    fun semHorarioNaoHaRestante() {
        tracker.started(info.copy(endsAtMillis = null))
        assertNull(tracker.remainingMillis())
    }

    @Test
    fun encerradaFicaMarcadaEFicaComOTempoZerado() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        assertTrue(tracker.view.value!!.ended)
    }

    @Test
    fun comprovanteEMotivoDeRecusaFicamNaProvaCerta() {
        tracker.started(info)
        tracker.receipt(TeacherMessage.ExamReceipt("p1", 1L, 1, "ABC234", 0, false))
        assertEquals("ABC234", tracker.view.value!!.receipt!!.code)
        tracker.refused("outra", "Entrega de outra prova.") // de outra prova: ignorado
        assertNull(tracker.view.value!!.refusal)
    }

    @Test
    fun entregaDepoisDoFimDeveSerMarcadaComoAtrasadaPorRede() {
        tracker.started(info)
        tracker.ended("p1", serverNowMillis = 100_000L)
        assertFalse(tracker.lateForEnd()) // encerrada ao vivo, sem falha de rede
        tracker.markDisconnected()
        assertTrue(tracker.lateForEnd()) // perdeu a conexão durante a prova
    }

    @Test
    fun sumirDoRelogioEMarcarFimLocalContaComoAtrasada() {
        tracker.started(info)
        local += 800_000L // quase 900 s: o aluno perdeu a conexão
        tracker.markDisconnected()
        local += 200_000L
        assertEquals(0L, tracker.remainingMillis())
        assertTrue(tracker.lateForEnd())
    }

    @Test
    fun tempoDeProvaSemHorarioContaDesdeOInicioDoProfessor() {
        tracker.started(info.copy(endsAtMillis = null, serverNowMillis = 100_000L)) // professor começou em 100 s
        local += 90_000L
        assertEquals(90_000L, tracker.elapsedMillis())
    }

    @Test
    fun reconectarNaProvaNaoApagaOComprovanteJaRecebido() {
        tracker.started(info)
        tracker.receipt(TeacherMessage.ExamReceipt("p1", 1L, 1, "ABC234", 0, false))
        tracker.started(info) // professor manda a prova de novo ao reconectar
        assertEquals("ABC234", tracker.view.value!!.receipt!!.code)
    }

    @Test
    fun questoesChegamComOProjetoLimpoDeNovoNoAluno() {
        val questions = listOf(
            ExamQuestionInfo("essay", "Explique.", emptyMap(), image = null),
            ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "x", "../fora.kt" to "y"), image = null),
        )
        tracker.started(info.copy(questions = questions))
        val view = tracker.view.value!!
        assertEquals(listOf("essay", "practical"), view.questions.map { it.kind })
        assertEquals(listOf("Explique.", "Programe."), view.questions.map { it.statement })
        assertEquals(mapOf("Main.kt" to "x"), view.questions[1].project)
        assertTrue(view.images.isEmpty())
    }

    // --- Imagens dos enunciados (Review Focus 3: professor falso manda imagem ruim) ---

    private val good = png(4)
    private val other = png(6)

    private fun ref(id: String, bytes: ByteArray) = ImageRef(id, bytes.size, ExamImageRules.sha256(bytes))

    private fun withImages(vararg refs: ImageRef) = info.copy(
        questions = refs.map { ExamQuestionInfo("essay", "Veja a figura.", emptyMap(), it) } +
            ExamQuestionInfo("practical", "Programe.", emptyMap(), image = null),
    )

    private fun base64(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)

    private fun imageState(id: String) = tracker.view.value!!.images[id]

    @Test
    fun imagensCitadasComecamCarregando() {
        tracker.started(withImages(ref("a.png", good), ref("b.png", other)))
        assertEquals(mapOf("a.png" to QuestionImage.Loading, "b.png" to QuestionImage.Loading), tracker.view.value!!.images)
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
        assertEquals(mapOf("a.png" to QuestionImage.Loading), tracker.view.value!!.images)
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

        val kept = tracker.view.value!!.questions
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

        assertEquals(listOf(ExamQuestionInfo.ESSAY, ExamQuestionInfo.PRACTICAL), tracker.view.value!!.questions.map { it.kind })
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

        val kept = tracker.view.value!!.questions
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
