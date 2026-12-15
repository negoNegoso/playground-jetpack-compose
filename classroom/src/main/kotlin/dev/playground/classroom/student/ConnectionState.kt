package dev.playground.classroom.student

import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.ClassroomSettings

/** Situação da conexão do playground do aluno com o professor. */
sealed interface ConnectionState {
    /** Procurando professores na rede (ou tentando de novo depois de uma queda). */
    data class Searching(val lastError: String? = null) : ConnectionState

    /** Mais de um professor na rede: o aluno escolhe. */
    data class ChoosingTeacher(val teachers: List<TeacherEndpoint>) : ConnectionState

    /** Abrindo a conexão TCP com [teacher]. */
    data class Connecting(val teacher: TeacherEndpoint) : ConnectionState

    /** Na aula: recebe enunciados, avisos e provas de [teacher]. */
    data class Connected(val teacher: TeacherEndpoint, val teacherName: String, val settings: ClassroomSettings) : ConnectionState
}
