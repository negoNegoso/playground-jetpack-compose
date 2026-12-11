package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus

/** Um computador de aluno visto pelo professor. [id] é o nome do computador. */
data class StudentPresence(
    val id: String,
    val machine: MachineInfo,
    val address: String,
    val status: StudentStatus,
    val connectedAtMillis: Long,
    /** Preenchido quando o computador saiu da rede; null enquanto conectado. */
    val disconnectedAtMillis: Long? = null,
) {
    val isOnline: Boolean get() = disconnectedAtMillis == null
}
