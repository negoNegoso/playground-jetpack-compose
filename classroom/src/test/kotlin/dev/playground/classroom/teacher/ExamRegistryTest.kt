package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamRegistryTest {
    private var now = 1_000_000L
    private val registry = ExamRegistry { now }
    private val files = mapOf("Main.kt" to "fun main() {}")
    private val questions = listOf(ExamQuestion.Practical("Programe.", project = files))

    private fun submission(lateByNetwork: Boolean = false, content: String = "fun main() {}") =
        StudentMessage.ExamSubmission(
            registry.current.value?.id.orEmpty(), mapOf("Main.kt" to content), submittedAtMillis = now, lateByNetwork = lateByNetwork,
        )

    @Test
    fun iniciarComHorarioDefineOFim() {
        assertTrue(registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10))
        assertEquals(now + 600_000L, registry.current.value?.endsAtMillis)
    }

    @Test
    fun guardaQuestoesECopiaDasImagens() {
        val bytes = byteArrayOf(1, 2, 3)
        val questions = listOf(
            ExamQuestion.Essay("Explique.", imageId = "a.png"),
            ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "x", "../fora.kt" to "y")),
        )
        assertTrue(registry.start("Prova Q", questions, mapOf("a.png" to bytes, "sobra.png" to byteArrayOf(9)), durationMinutes = 10))
        bytes[0] = 7 // mexer no original depois do início não muda a prova

        val run = registry.current.value!!
        assertEquals(2, run.questions.size)
        assertEquals(mapOf("Main.kt" to "x"), run.questions[1].project)
        assertEquals(setOf("a.png"), run.images.keys)
        assertEquals(listOf<Byte>(1, 2, 3), run.images.getValue("a.png").toList())
    }

    @Test
    fun questaoComImagemQueNaoVeioFicaSemImagem() {
        registry.start("Prova Q", listOf(ExamQuestion.Essay("Explique.", imageId = "sumiu.png")), emptyMap(), durationMinutes = 10)
        assertNull(registry.current.value!!.questions.single().imageId)
        assertTrue(registry.current.value!!.images.isEmpty())
    }

    @Test
    fun prorrogarSomaMinutosAoFim() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10)
        assertTrue(registry.extend(minutes = 5))
        assertEquals(now + 900_000L, registry.current.value?.endsAtMillis)
    }

    @Test
    fun semHorarioNaoTemFimENaoPodeSerProrrogada() {
        registry.start("Prova livre", questions, emptyMap(), durationMinutes = null)
        assertNull(registry.current.value?.endsAtMillis)
        assertFalse(registry.extend(minutes = 5))
    }

    @Test
    fun duracaoForaDosLimitesNaoInicia() {
        assertFalse(registry.start("Curta", questions, emptyMap(), durationMinutes = 4))
        assertFalse(registry.start("Longa", questions, emptyMap(), durationMinutes = 361))
        assertNull(registry.current.value)
    }

    @Test
    fun comHorarioTerminaSozinhoNoFim() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        now += 299_999L
        registry.expireIfDue()
        assertFalse(registry.current.value!!.ended)
        now += 1L
        registry.expireIfDue()
        assertTrue(registry.current.value!!.ended)
    }

    @Test
    fun semHorarioSoTerminaComEncerrar() {
        registry.start("Prova livre", questions, emptyMap(), durationMinutes = null)
        now += 3_600_000L
        registry.expireIfDue()
        assertFalse(registry.current.value!!.ended)
        assertTrue(registry.end())
        assertTrue(registry.current.value!!.ended)
    }

    @Test
    fun entregaAntesDoFimEAceita() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10)
        val result = registry.recordSubmission("PC-01", submission())
        assertIs<SubmitResult.Accepted>(result)
    }

    @Test
    fun reenvioDaMesmaEntregaDepoisDaToleranciaDevolveOComprovante() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        val first = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission()))
        now += 300_000L + ExamRegistry.END_GRACE_MILLIS + 1L
        registry.expireIfDue()
        // O aluno perdeu o comprovante e reenvia a mesma entrega: recebe o comprovante de novo.
        val again = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission()))
        assertTrue(again.isDuplicate)
        assertEquals(first.receipt.code, again.receipt.code)
    }

    @Test
    fun entregaNoLimiteDaToleranciaEhAceita() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        now += 300_000L + ExamRegistry.END_GRACE_MILLIS
        registry.expireIfDue()
        assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission()))
    }

    @Test
    fun entregaMarcadaComoAtrasadaComAProvaAindaAbertaChegaNoPrazo() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10)
        // Reenvio de "Entregar agora" feito sem rede: chega com a prova aberta, então está no prazo.
        val result = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission(lateByNetwork = true)))
        assertFalse(result.delivery.lateByNetwork)
        assertFalse(result.receipt.lateByNetwork)
    }

    @Test
    fun entregaAtrasadaNaoSubstituiAQueChegouNoPrazo() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        val onTime = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission(content = "fun main() { 1 }")))
        now += 300_000L + ExamRegistry.END_GRACE_MILLIS + 1L
        registry.expireIfDue()
        // App reaberto depois do fim reenvia as pastas (talvez editadas): fica valendo a entrega do prazo.
        val late = assertIs<SubmitResult.Accepted>(
            registry.recordSubmission("PC-01", submission(lateByNetwork = true, content = "fun main() { 2 }")),
        )
        assertTrue(late.isDuplicate)
        assertEquals(onTime.receipt.code, late.receipt.code)
        assertEquals("fun main() { 1 }", registry.runs.value.single().deliveries.getValue("PC-01").files.getValue("Main.kt"))
    }

    @Test
    fun entregaDepoisDaToleranciaDoFimSemMarcaDeRedeEhRecusada() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        now += 300_000L + ExamRegistry.END_GRACE_MILLIS + 1L
        registry.expireIfDue()
        val refused = assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", submission(lateByNetwork = false)))
        assertEquals("A prova já terminou.", refused.reason)
    }

    @Test
    fun professorEncerraEEntregaSemMarcaDentroDaToleranciaEhAceitaNoPrazo() {
        registry.start("Prova livre", questions, emptyMap(), durationMinutes = null)
        now += 120_000L
        assertTrue(registry.end())
        assertEquals(now, registry.current.value!!.endedAtMillis)

        now += 10_000L
        val accepted = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission(lateByNetwork = false)))
        assertFalse(accepted.delivery.lateByNetwork)
        assertFalse(accepted.receipt.lateByNetwork)
    }

    @Test
    fun professorEncerraEEntregaSemMarca61SegundosDepoisEhRecusada() {
        registry.start("Prova livre", questions, emptyMap(), durationMinutes = null)
        assertTrue(registry.end())
        now += 61_000L
        val refused = assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", submission(lateByNetwork = false)))
        assertEquals("A prova já terminou.", refused.reason)
    }

    @Test
    fun tempoAcabaEEntregaSemMarcaDentroDaToleranciaEhAceitaNoPrazo() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        val endsAt = registry.current.value!!.endsAtMillis!!
        // O relógio passa do fim antes de alguém conferir: o fim registrado é o horário marcado, não a conferência.
        now = endsAt + 4_000L
        registry.expireIfDue()
        assertEquals(endsAt, registry.current.value!!.endedAtMillis)

        now = endsAt + 10_000L
        val accepted = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission(lateByNetwork = false)))
        assertFalse(accepted.delivery.lateByNetwork)
    }

    @Test
    fun tempoAcabaEEntregaSemMarca61SegundosDepoisEhRecusada() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        val endsAt = registry.current.value!!.endsAtMillis!!
        now = endsAt + 61_000L
        val refused = assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", submission(lateByNetwork = false)))
        assertEquals("A prova já terminou.", refused.reason)
    }

    @Test
    fun entregaComMarcaDeRedeMuitoDepoisDoFimContinuaAceita() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        now += 300_000L + 3_600_000L
        val accepted = assertIs<SubmitResult.Accepted>(registry.recordSubmission("PC-01", submission(lateByNetwork = true)))
        assertTrue(accepted.delivery.lateByNetwork)
    }

    @Test
    fun entregaAtrasadaPorRedeEhAceitaEMarcada() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 5)
        now += 300_000L
        registry.expireIfDue()
        val accepted = registry.recordSubmission("PC-01", submission(lateByNetwork = true))
        assertIs<SubmitResult.Accepted>(accepted)
        assertTrue(accepted.delivery.lateByNetwork)
    }

    @Test
    fun reenvioComMesmoConteudoDevolveOMesmoComprovante() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10)
        val first = registry.recordSubmission("PC-01", submission()) as SubmitResult.Accepted
        val again = registry.recordSubmission("PC-01", submission()) as SubmitResult.Accepted
        assertEquals(first.receipt.code, again.receipt.code)
        assertTrue(again.isDuplicate)
    }

    @Test
    fun ultimaEntregaDoAlunoEhAQueFica() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10)
        registry.recordSubmission("PC-01", submission(content = "versão 1"))
        val second = registry.recordSubmission("PC-01", submission(content = "versão 2")) as SubmitResult.Accepted
        assertFalse(second.isDuplicate)
        assertEquals("versão 2", registry.current.value!!.deliveries["PC-01"]!!.files["Main.kt"])
    }

    @Test
    fun comprovanteTrazCodigoEArquivos() {
        registry.start("Prova 1", questions, emptyMap(), durationMinutes = 10)
        val accepted = registry.recordSubmission("PC-01", submission()) as SubmitResult.Accepted
        val receipt = accepted.receipt
        assertNotNull(receipt.code)
        assertEquals(6, receipt.code.length)
        assertEquals(1, receipt.fileCount)
        assertEquals(0, receipt.droppedFiles)
        assertIs<TeacherMessage.ExamReceipt>(receipt)
    }

    @Test
    fun semProvaRodandoEntregaEhRecusada() {
        assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", submission()))
    }
}
