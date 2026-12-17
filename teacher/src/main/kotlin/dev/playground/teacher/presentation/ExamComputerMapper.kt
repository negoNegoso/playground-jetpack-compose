package dev.playground.teacher.presentation

import androidx.compose.runtime.Immutable
import dev.playground.classroom.teacher.StudentPresence

/** Um computador na lista "Escolher computadores" do diálogo Aplicar. */
@Immutable
data class ExamComputerChoice(
    val id: String,
    val name: String,
    /** "Semestre 2026/2" ou "Sem semestre", seguido de " · também em: LDDM" se já está em provas abertas. */
    val detail: String,
)

/** Monta a lista de computadores que podem receber uma prova (regra 4b: alvo "computadores escolhidos"). */
object ExamComputerMapper {
    /**
     * Só os conectados, em ordem de nome. [inExam]: títulos das provas abertas de cada computador; quem já está
     * em prova pode ser marcado (v3.0.0: várias provas ao mesmo tempo), a linha só informa em quais.
     */
    fun map(
        students: List<StudentPresence>,
        inExam: Map<String, List<String>>,
        semesterNames: Map<String, String>,
    ): List<ExamComputerChoice> = students
        .filter { it.isOnline }
        .sortedBy { it.machine.hostName.lowercase() }
        .map { presence ->
            val semester = presence.semesterId?.let(semesterNames::get)?.let { "Semestre $it" } ?: "Sem semestre"
            val exams = inExam[presence.id].orEmpty()
            ExamComputerChoice(
                id = presence.id,
                name = presence.machine.hostName,
                detail = if (exams.isEmpty()) semester else "$semester · também em: ${exams.joinToString(", ")}",
            )
        }
}
