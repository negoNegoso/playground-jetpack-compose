package dev.playground.app.classroom

import dev.playground.classroom.protocol.TeacherMessage
import dev.playground.classroom.student.ExamView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamBandMapperTest {
    private fun view(
        endsAt: Long? = 900_000L,
        ended: Boolean = false,
        receipt: TeacherMessage.ExamReceipt? = null,
        refusal: String? = null,
    ) = ExamView(
        examId = "p1", title = "Prova 1", questions = emptyList(), endsAtMillis = endsAt,
        serverNowMillis = 0L, startedAtMillis = 0L, receivedAtMillis = 0L,
        ended = ended, receipt = receipt, refusal = refusal,
    )

    @Test
    fun semProvaNaoHaFaixa() {
        assertNull(ExamBandMapper.map(null, remainingMillis = null, elapsedMillis = null))
    }

    @Test
    fun comHorarioMostraOQueFalta() {
        val band = ExamBandMapper.map(view(), remainingMillis = 272_000L, elapsedMillis = 0L)!!
        assertEquals("Faltam 04:32", band.timeText)
        assertTrue(band.canSubmitNow)
    }

    @Test
    fun semHorarioMostraTempoDeProva() {
        val band = ExamBandMapper.map(view(endsAt = null), remainingMillis = null, elapsedMillis = 730_000L)!!
        assertEquals("Tempo de prova 12:10 · termina quando o professor encerrar", band.timeText)
    }

    @Test
    fun comprovanteMostraHorarioECodigo() {
        // 13:05 em UTC-3 não depende do fuso: o texto usa o relógio local, então só conferimos o código e o formato.
        val receipt = TeacherMessage.ExamReceipt(
            "p1", receivedAtMillis = 1_000L, fileCount = 1, code = "ABC234", droppedFiles = 0, lateByNetwork = false,
        )
        val band = ExamBandMapper.map(view(ended = true, receipt = receipt), remainingMillis = 0L, elapsedMillis = 0L)!!
        assertTrue(band.receiptText!!.startsWith("Entregue às "))
        assertTrue(band.receiptText!!.endsWith(" · código ABC234"))
        assertFalse(band.canSubmitNow)
    }

    @Test
    fun encerradaSemComprovanteDizQueEstaEntregando() {
        val band = ExamBandMapper.map(view(ended = true), remainingMillis = 0L, elapsedMillis = 0L)!!
        assertEquals("Prova encerrada. Entregando…", band.timeText)
        assertFalse(band.canSubmitNow)
    }

    @Test
    fun recusaAparece() {
        val band = ExamBandMapper.map(view(refusal = "A prova já terminou."), remainingMillis = 0L, elapsedMillis = 0L)!!
        assertEquals("A prova já terminou.", band.refusal)
    }
}
