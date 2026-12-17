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

    /** Achado 2b da revisão final: a faixa diz qual questão não coube na entrega. */
    @Test
    fun questaoGrandeDemaisApareceNaFaixa() {
        val one = ExamBandMapper.map(view().copy(oversized = listOf(3)), remainingMillis = 1L, elapsedMillis = 0L)!!
        assertEquals("A questão 3 é grande demais para a entrega: só parte dela foi enviada.", one.warning)

        val two = ExamBandMapper.map(view().copy(oversized = listOf(3, 4)), remainingMillis = 1L, elapsedMillis = 0L)!!
        assertEquals("As questões 3 e 4 são grandes demais para a entrega: só parte delas foi enviada.", two.warning)

        assertNull(ExamBandMapper.map(view(), remainingMillis = 1L, elapsedMillis = 0L)!!.warning)
    }

    private val receipt = TeacherMessage.ExamReceipt("p1", 0L, 1, "ABC234", 0, lateByNetwork = false)

    @Test
    fun tempoCurtoDaAba() {
        assertEquals("42:17", ExamBandMapper.shortTime(view(), remainingMillis = 2_537_000L))
        assertEquals("1:12:05", ExamBandMapper.shortTime(view(), remainingMillis = 4_325_000L))
        assertEquals("Sem horário", ExamBandMapper.shortTime(view(endsAt = null), remainingMillis = null))
        assertEquals("Encerrada", ExamBandMapper.shortTime(view(ended = true), remainingMillis = 0L))
        assertEquals("Entregue", ExamBandMapper.shortTime(view(ended = true, receipt = receipt), remainingMillis = 0L))
    }

    @Test
    fun abasSoComDuasProvasOuMais() {
        val one = listOf(view())
        val selection = ExamSelection().reconcile(listOf("p1"))
        assertNull(ExamBandMapper.tabs(one, selection) { 60_000L })
        val two = one + view().copy(examId = "p2", title = "Prova 2")
        val tabs = ExamBandMapper.tabs(two, selection.reconcile(listOf("p1", "p2"))) { 60_000L }!!
        assertEquals("p1", tabs.selectedId)
        assertEquals(listOf("Prova 1", "Prova 2"), tabs.exams.map { it.title })
        assertEquals(listOf(false, true), tabs.exams.map { it.isNew })
        assertEquals(listOf("01:00", "01:00"), tabs.exams.map { it.timeText })
    }
}
