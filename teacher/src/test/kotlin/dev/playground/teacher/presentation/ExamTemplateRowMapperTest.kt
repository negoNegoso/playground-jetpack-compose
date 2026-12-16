package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.teacher.ExamTemplate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExamTemplateRowMapperTest {
    private val essay = ExamQuestion.Essay("Explique.")
    private val practical = ExamQuestion.Practical("Programe.", project = mapOf("Main.kt" to "fun main() {}"))

    private fun template(minutes: Int?, questions: List<ExamQuestion> = listOf(essay, practical)) = ExamTemplate(
        id = "t1",
        title = "Prova 1",
        questions = questions,
        durationMinutes = minutes,
    )

    @Test
    fun horarioSemHorarioMinutosEHoras() {
        assertEquals("Sem horário", ExamTemplateRowMapper.timeTextOf(null))
        assertEquals("45 min", ExamTemplateRowMapper.timeTextOf(45))
        assertEquals("1 h", ExamTemplateRowMapper.timeTextOf(60))
        assertEquals("1 h 30 min", ExamTemplateRowMapper.timeTextOf(90))
    }

    @Test
    fun linhaTemTituloHorarioEComposicao() {
        val row = ExamTemplateRowMapper.map(template(minutes = 90, questions = listOf(essay, essay, practical)))
        assertEquals("t1", row.id)
        assertEquals("Prova 1", row.title)
        assertEquals("1 h 30 min", row.timeText)
        assertEquals("2 dissertativas · 1 prática", row.compositionText)
        assertNull(row.incompleteText)
    }

    @Test
    fun composicaoNoSingularENoPlural() {
        assertEquals("1 dissertativa · 2 práticas", ExamTemplateRowMapper.map(template(null, listOf(essay, practical, practical))).compositionText)
    }

    @Test
    fun provaLegadaFicaIncompletaPorFaltaDeDissertativa() {
        val legacyQuestion = ExamQuestion.Practical("(enunciado na pasta do projeto)", project = mapOf("Main.kt" to "x"))
        val legacy = ExamTemplate("t1", "Antiga", listOf(legacyQuestion), null)
        val row = ExamTemplateRowMapper.map(legacy)
        assertEquals("0 dissertativas · 1 prática", row.compositionText)
        assertEquals("Incompleta: falta a questão dissertativa", row.incompleteText)
    }

    @Test
    fun faltaPraticaEOutrosProblemas() {
        assertEquals("Incompleta: falta a questão prática", ExamTemplateRowMapper.map(template(null, listOf(essay))).incompleteText)
        assertEquals(
            "Incompleta: edite a prova",
            ExamTemplateRowMapper.map(template(null, listOf(ExamQuestion.Essay(" "), practical))).incompleteText,
        )
    }
}
