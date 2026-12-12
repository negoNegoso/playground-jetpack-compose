package dev.playground.classroom.teacher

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

    private fun submission(lateByNetwork: Boolean = false, content: String = "fun main() {}") =
        StudentMessage.ExamSubmission(registry.current.value?.id.orEmpty(), mapOf("Main.kt" to content), submittedAtMillis = now, lateByNetwork = lateByNetwork)

    @Test
    fun iniciarComHorarioDefineOFim() {
        assertTrue(registry.start("Prova 1", files, durationMinutes = 10))
        assertEquals(now + 600_000L, registry.current.value?.endsAtMillis)
    }

    @Test
    fun prorrogarSomaMinutosAoFim() {
        registry.start("Prova 1", files, durationMinutes = 10)
        assertTrue(registry.extend(minutes = 5))
        assertEquals(now + 900_000L, registry.current.value?.endsAtMillis)
    }

    @Test
    fun semHorarioNaoTemFimENaoPodeSerProrrogada() {
        registry.start("Prova livre", files, durationMinutes = null)
        assertNull(registry.current.value?.endsAtMillis)
        assertFalse(registry.extend(minutes = 5))
    }

    @Test
    fun duracaoForaDosLimitesNaoInicia() {
        assertFalse(registry.start("Curta", files, durationMinutes = 4))
        assertFalse(registry.start("Longa", files, durationMinutes = 361))
        assertNull(registry.current.value)
    }

    @Test
    fun umaProvaDeCadaVez() {
        assertTrue(registry.start("Prova 1", files, durationMinutes = 10))
        assertFalse(registry.start("Prova 2", files, durationMinutes = 10))
    }

    @Test
    fun comHorarioTerminaSozinhoNoFim() {
        registry.start("Prova 1", files, durationMinutes = 5)
        now += 299_999L
        registry.expireIfDue()
        assertFalse(registry.current.value!!.ended)
        now += 1L
        registry.expireIfDue()
        assertTrue(registry.current.value!!.ended)
    }

    @Test
    fun semHorarioSoTerminaComEncerrar() {
        registry.start("Prova livre", files, durationMinutes = null)
        now += 3_600_000L
        registry.expireIfDue()
        assertFalse(registry.current.value!!.ended)
        assertTrue(registry.end())
        assertTrue(registry.current.value!!.ended)
    }

    @Test
    fun entregaAntesDoFimEAceita() {
        registry.start("Prova 1", files, durationMinutes = 10)
        val result = registry.recordSubmission("PC-01", submission())
        assertIs<SubmitResult.Accepted>(result)
    }

    @Test
    fun entregaDepoisDoFimSemMarcaDeRedeEhRecusada() {
        registry.start("Prova 1", files, durationMinutes = 5)
        now += 300_000L
        registry.expireIfDue()
        assertIs<SubmitResult.Refused>(registry.recordSubmission("PC-01", submission(lateByNetwork = false)))
    }

    @Test
    fun entregaAtrasadaPorRedeEhAceitaEMarcada() {
        registry.start("Prova 1", files, durationMinutes = 5)
        now += 300_000L
        registry.expireIfDue()
        val accepted = registry.recordSubmission("PC-01", submission(lateByNetwork = true))
        assertIs<SubmitResult.Accepted>(accepted)
        assertTrue(accepted.delivery.lateByNetwork)
    }

    @Test
    fun reenvioComMesmoConteudoDevolveOMesmoComprovante() {
        registry.start("Prova 1", files, durationMinutes = 10)
        val first = registry.recordSubmission("PC-01", submission()) as SubmitResult.Accepted
        val again = registry.recordSubmission("PC-01", submission()) as SubmitResult.Accepted
        assertEquals(first.receipt.code, again.receipt.code)
        assertTrue(again.isDuplicate)
    }

    @Test
    fun ultimaEntregaDoAlunoEhAQueFica() {
        registry.start("Prova 1", files, durationMinutes = 10)
        registry.recordSubmission("PC-01", submission(content = "versão 1"))
        val second = registry.recordSubmission("PC-01", submission(content = "versão 2")) as SubmitResult.Accepted
        assertFalse(second.isDuplicate)
        assertEquals("versão 2", registry.current.value!!.deliveries["PC-01"]!!.files["Main.kt"])
    }

    @Test
    fun comprovanteTrazCodigoEArquivos() {
        registry.start("Prova 1", files, durationMinutes = 10)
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
