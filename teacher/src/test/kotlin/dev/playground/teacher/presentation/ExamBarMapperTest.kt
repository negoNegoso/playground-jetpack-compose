package dev.playground.teacher.presentation

import dev.playground.classroom.teacher.Delivery
import dev.playground.classroom.teacher.ExamRun
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamBarMapperTest {
    private val start = 1_000_000L
    private fun run(endsAt: Long?, ended: Boolean = false, deliveries: Map<String, Delivery> = emptyMap()) =
        ExamRun(
            id = "p1", title = "Prova 1", questions = emptyList(), images = emptyMap(), startedAtMillis = start, endsAtMillis = endsAt,
            ended = ended, deliveries = deliveries,
        )

    @Test
    fun barraCarregaOIdDaProvaParaAcaoPorProva() {
        val state = ExamBarMapper.map(run(endsAt = null), nowMillis = start, connectedCount = 0)!!
        assertEquals("p1", state.examId)
    }

    @Test
    fun semProvaNaoHaBarra() {
        assertNull(ExamBarMapper.map(null, nowMillis = start, connectedCount = 3))
    }

    @Test
    fun comHorarioMostraOTempoQueFalta() {
        val state = ExamBarMapper.map(run(endsAt = start + 272_000L), nowMillis = start, connectedCount = 3)!!
        assertEquals("Faltam 04:32", state.timeText)
        assertTrue(state.isTimed)
    }

    @Test
    fun semHorarioMostraTempoDeProvaSemFim() {
        val state = ExamBarMapper.map(run(endsAt = null), nowMillis = start + 730_000L, connectedCount = 3)!!
        assertEquals("Tempo de prova 12:10 · termina quando o professor encerrar", state.timeText)
        assertTrue(!state.isTimed)
    }

    @Test
    fun encerradaMostraEncerrada() {
        val state = ExamBarMapper.map(run(endsAt = start + 60_000L, ended = true), nowMillis = start + 90_000L, connectedCount = 3)!!
        assertEquals("Prova encerrada", state.timeText)
        assertTrue(state.isEnded)
    }

    @Test
    fun contaEntregasSobreOsConectados() {
        val delivery = Delivery(emptyMap(), "ABC234", 1L, 2L, false, 0)
        val state = ExamBarMapper.map(run(endsAt = null, deliveries = mapOf("PC-01" to delivery)), nowMillis = start, connectedCount = 4)!!
        assertEquals("Entregas: 1 de 4 conectados", state.deliveriesText)
    }
}
