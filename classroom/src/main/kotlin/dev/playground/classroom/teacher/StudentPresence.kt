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
    /** Quando o aluno levantou a mão; null se está abaixada. */
    val handRaisedAtMillis: Long? = null,
    /** Semestre escolhido ao conectar; null se o aluno tocou em "Agora não". */
    val semesterId: String? = null,
) {
    val isHandRaised: Boolean get() = handRaisedAtMillis != null && isOnline

    val isOnline: Boolean get() = disconnectedAtMillis == null
}
