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

    /** Offline primeiro (precisam de atenção), depois por nome do computador. */
    val students: StateFlow<List<StudentPresence>> = _students.asStateFlow()

    fun connected(sessionId: Long, machine: MachineInfo, address: String, status: StudentStatus) = mutate {
        it + (machine.hostName to Entry(StudentPresence(machine.hostName, machine, address, status, clock()), sessionId))
    }

    fun statusChanged(sessionId: Long, id: String, status: StudentStatus) = mutate { map ->
        val entry = map[id]?.takeIf { it.sessionId == sessionId } ?: return@mutate map
        map + (id to entry.copy(presence = entry.presence.copy(status = status)))
    }

    fun disconnected(sessionId: Long, id: String) = mutate { map ->
        val entry = map[id]?.takeIf { it.sessionId == sessionId && it.presence.isOnline } ?: return@mutate map
        map + (id to entry.copy(presence = entry.presence.copy(disconnectedAtMillis = clock())))
    }

    /** Tira da lista um computador que saiu (o professor já viu o aviso). */
    fun dismiss(id: String) = mutate { map -> if (map[id]?.presence?.isOnline == false) map - id else map }

    private fun mutate(change: (Map<String, Entry>) -> Map<String, Entry>) {
        entries.update(change)
        _students.value = entries.value.values.map { it.presence }
            .sortedWith(compareBy<StudentPresence> { it.isOnline }.thenBy { it.id.lowercase() })
    }
}
