package dev.playground.teacher.presentation

import dev.playground.classroom.teacher.ExamTemplate

/** Uma linha da tabela "Provas cadastradas". Só texto: a tela não calcula nada. */
data class ExamTemplateRow(
    val id: String,
    val title: String,
    val timeText: String,
    val filesText: String,
)

object ExamTemplateRowMapper {
    fun map(template: ExamTemplate): ExamTemplateRow = ExamTemplateRow(
        id = template.id,
        title = template.title,
        timeText = timeTextOf(template.durationMinutes),
        filesText = template.files.size.toString(),
    )

    /** Nulo: sem horário. Abaixo de uma hora: minutos. Dali em diante: horas, com minutos se houver. */
    fun timeTextOf(minutes: Int?): String = when {
        minutes == null -> "Sem horário"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
