package dev.playground.teacher.presentation

import dev.playground.classroom.teacher.ExamTemplate
import kotlin.test.Test
import kotlin.test.assertEquals

class ExamTemplateRowMapperTest {
    private fun template(minutes: Int?, files: Int = 2) = ExamTemplate(
        id = "t1",
        title = "Prova 1",
        files = (1..files).associate { "F$it.kt" to "x" },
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
    fun linhaTemTituloHorarioEQuantidadeDeArquivos() {
        val row = ExamTemplateRowMapper.map(template(minutes = 90, files = 3))
        assertEquals("t1", row.id)
        assertEquals("Prova 1", row.title)
        assertEquals("1 h 30 min", row.timeText)
        assertEquals("3", row.filesText)
    }
}
