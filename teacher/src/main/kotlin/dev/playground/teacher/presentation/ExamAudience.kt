package dev.playground.teacher.presentation

import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.StudentPresence

/** Quem uma prova alcança, pelo alvo dela (regras 3 e 4 da etapa 4b). Função pura: sem estado. */
object ExamAudience {
    fun reaches(target: ExamTarget, student: StudentPresence): Boolean = when (target) {
        ExamTarget.AllFree -> true
        is ExamTarget.Semester -> student.semesterId == target.semesterId
        is ExamTarget.Computers -> student.id in target.names
    }
}
