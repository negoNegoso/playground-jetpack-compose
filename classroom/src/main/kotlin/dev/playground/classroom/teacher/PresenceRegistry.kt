package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.StudentStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Quem está (ou esteve) conectado. Cada conexão tem um [sessionId] para que uma
 * conexão antiga, ao cair, não marque como offline um aluno que já reconectou.
 */
class PresenceRegistry(private val clock: () -> Long = System::currentTimeMillis) {
    private data class Entry(val presence: StudentPresence, val sessionId: Long)

    private val entries = MutableStateFlow<Map<String, Entry>>(emptyMap())
    private val _students = MutableStateFlow<List<StudentPresence>>(emptyList())

    /** Offline primeiro, depois mãos levantadas (por ordem de chegada), depois por nome do computador. */
    val students: StateFlow<List<StudentPresence>> = _students.asStateFlow()

    fun connected(
        sessionId: Long,
        machine: MachineInfo,
        address: String,
        status: StudentStatus,
        handRaised: Boolean = false,
        semesterId: String? = null,
    ) =
        mutate {
            val now = clock()
            val presence = StudentPresence(
                machine.hostName, machine, address, status, now,
                handRaisedAtMillis = now.takeIf { handRaised },
                semesterId = semesterId,
            )
            it + (machine.hostName to Entry(presence, sessionId))
        }

    fun handChanged(sessionId: Long, id: String, raised: Boolean) = mutate { map ->
        val entry = map[id]?.takeIf { it.sessionId == sessionId } ?: return@mutate map
        val at = if (raised) entry.presence.handRaisedAtMillis ?: clock() else null
        map + (id to entry.copy(presence = entry.presence.copy(handRaisedAtMillis = at)))
    }

    /** Professor atendeu: abaixa a mão (vale para qualquer conexão do aluno). */
    fun lowerHand(id: String) = mutate { map ->
        val entry = map[id] ?: return@mutate map
        map + (id to entry.copy(presence = entry.presence.copy(handRaisedAtMillis = null)))
    }

    fun statusChanged(sessionId: Long, id: String, status: StudentStatus) = mutate { map ->
        val entry = map[id]?.takeIf { it.sessionId == sessionId } ?: return@mutate map
        map + (id to entry.copy(presence = entry.presence.copy(status = status)))
    }

    fun disconnected(sessionId: Long, id: String) = mutate { map ->
        val entry = map[id]?.takeIf { it.sessionId == sessionId && it.presence.isOnline } ?: return@mutate map
        map + (id to entry.copy(presence = entry.presence.copy(disconnectedAtMillis = clock())))
    }

    /** Professor muda o semestre de um aluno (regra S5). Quem não existe fica como está. */
    fun semesterChanged(id: String, semesterId: String?) = mutate { map ->
        val entry = map[id] ?: return@mutate map
        map + (id to entry.copy(presence = entry.presence.copy(semesterId = semesterId)))
    }

    /** Tira da lista um computador que saiu (o professor já viu o aviso). */
    fun dismiss(id: String) = mutate { map -> if (map[id]?.presence?.isOnline == false) map - id else map }

    private fun mutate(change: (Map<String, Entry>) -> Map<String, Entry>) {
        entries.update(change)
        _students.value = entries.value.values.map { it.presence }
            .sortedWith(
                compareBy<StudentPresence> { it.isOnline }
                    .thenBy { it.handRaisedAtMillis.takeIf { _ -> it.isHandRaised } ?: Long.MAX_VALUE }
                    .thenBy { it.id.lowercase() },
            )
    }
}
