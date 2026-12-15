package dev.playground.teacher.presentation

import androidx.compose.runtime.Immutable
import dev.playground.classroom.teacher.StudentPresence

/** Um computador na lista "Escolher computadores" do diálogo Aplicar. */
@Immutable
data class ExamComputerChoice(
    val id: String,
    val name: String,
    /** "Semestre 2026/2", "Sem semestre" ou "Já está em outra prova". */
    val detail: String,
    /** Já está numa prova que não terminou: aparece, mas não pode ser marcado. */
    val busy: Boolean,
)

/** Monta a lista de computadores que podem receber uma prova (regra 4b: alvo "computadores escolhidos"). */
object ExamComputerMapper {
    /** Só os conectados, em ordem de nome. [busy]: ids que já estão numa prova que não terminou. */
    fun map(
        students: List<StudentPresence>,
        busy: Set<String>,
        semesterNames: Map<String, String>,
    ): List<ExamComputerChoice> = students
        .filter { it.isOnline }
        .sortedBy { it.machine.hostName.lowercase() }
        .map { presence ->
            val isBusy = presence.id in busy
            ExamComputerChoice(
                id = presence.id,
                name = presence.machine.hostName,
                detail = when {
                    isBusy -> "Já está em outra prova"
                    else -> presence.semesterId?.let(semesterNames::get)?.let { "Semestre $it" } ?: "Sem semestre"
                },
                busy = isBusy,
            )
        }
}
