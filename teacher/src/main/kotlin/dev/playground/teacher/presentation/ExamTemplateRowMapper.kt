package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ExamQuestion
import dev.playground.classroom.protocol.ExamQuestionRules
import dev.playground.classroom.protocol.QuestionProblem
import dev.playground.classroom.teacher.ExamTemplate

/** Uma linha da tabela "Provas cadastradas". Só texto: a tela não calcula nada. */
data class ExamTemplateRow(
    /** Id da prova cadastrada. */
    val id: String,
    /** Título da prova. */
    val title: String,
    /** Horário da prova, como "1 h 30 min" ou "Sem horário". */
    val timeText: String,
    /** Composição, como "2 dissertativas · 1 prática". */
    val compositionText: String,
    /** Aviso de prova incompleta (não pode ser aplicada); nulo quando a prova está pronta. */
    val incompleteText: String?,
)

/** Monta as linhas de "Provas cadastradas" a partir das provas do cadastro. */
object ExamTemplateRowMapper {
    /** Linha de [template]. */
    fun map(template: ExamTemplate): ExamTemplateRow = ExamTemplateRow(
        id = template.id,
        title = template.title,
        timeText = timeTextOf(template.durationMinutes),
        compositionText = compositionTextOf(template.questions),
        incompleteText = incompleteTextOf(template.questions),
    )

    /** Nulo: sem horário. Abaixo de uma hora: minutos. Dali em diante: horas, com minutos se houver. */
    fun timeTextOf(minutes: Int?): String = when {
        minutes == null -> "Sem horário"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }

    private fun compositionTextOf(questions: List<ExamQuestion>): String {
        val essays = questions.count { it is ExamQuestion.Essay }
        val practicals = questions.count { it is ExamQuestion.Practical }
        val essayText = if (essays == 1) "1 dissertativa" else "$essays dissertativas"
        val practicalText = if (practicals == 1) "1 prática" else "$practicals práticas"
        return "$essayText · $practicalText"
    }

    private fun incompleteTextOf(questions: List<ExamQuestion>): String? {
        val problems = ExamQuestionRules.problems(questions)
        return when {
            problems.isEmpty() -> null
            QuestionProblem.MissingEssay in problems -> "Incompleta: falta a questão dissertativa"
            QuestionProblem.MissingPractical in problems -> "Incompleta: falta a questão prática"
            else -> "Incompleta: edite a prova"
        }
    }
}
