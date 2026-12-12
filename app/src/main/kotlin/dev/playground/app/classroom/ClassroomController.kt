package dev.playground.app.classroom

import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.classroom.discovery.TeacherDiscovery
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.discovery.UdpTeacherDiscovery
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.ClassroomEvent
import dev.playground.classroom.student.UpdateOffer
import dev.playground.classroom.student.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Liga o playground à aula do professor (padrão Facade sobre [ClassroomClient]).
 *
 * Regra do professor: se algo da rede der errado, o playground abre e funciona
 * normalmente, com o modo prova ligado. Por isso nada aqui lança exceção e
 * [create] devolve null em vez de falhar.
 */
class ClassroomController private constructor(
    private val client: ClassroomClient,
    playgroundState: StateFlow<PlaygroundUiState>,
    scope: CoroutineScope,
    onUpdateOffer: (UpdateOffer) -> Unit,
    onAssignment: (Assignment) -> Unit,
) {
    private val announcement = MutableStateFlow<String?>(null)
    private val assignmentLimiter = RateLimiter(MAX_ASSIGNMENTS_PER_MINUTE, windowMillis = 60_000)

    val state: StateFlow<ClassroomUiState> = combine(client.state, client.handRaised, announcement, ::toUiState)
        .stateIn(scope, SharingStarted.Eagerly, ClassroomUiState())

    init {
        scope.launch {
            runCatching {
                playgroundState.map(StudentStatusMapper::from).distinctUntilChanged().collect(client::updateStatus)
            }
        }
        scope.launch { runCatching { client.updateOffers.collect { runCatching { onUpdateOffer(it) } } } }
        scope.launch {
            runCatching {
                client.events.collect { event ->
                    runCatching {
                        when (event) {
                            is ClassroomEvent.AssignmentReceived ->
                                if (assignmentLimiter.tryAcquire()) onAssignment(event.assignment)
                            is ClassroomEvent.AnnouncementReceived -> announcement.value = event.text
                        }
                    }
                }
            }
        }
        client.start()
    }

    /** Endereço digitado pelo aluno. Devolve a mensagem de erro, ou null se aceitou. */
    fun connectTo(address: String): String? {
        val endpoint = TeacherEndpoint.parse(address) ?: return "Endereço inválido. Exemplo: 192.168.0.10"
        connectTo(endpoint)
        return null
    }

    fun connectTo(teacher: TeacherEndpoint) {
        runCatching { client.connectTo(teacher) }
    }

    fun toggleHand() {
        runCatching { client.setHandRaised(!client.handRaised.value) }
    }

    fun dismissAnnouncement() {
        announcement.value = null
    }

    private fun toUiState(state: ConnectionState, handRaised: Boolean, announcement: String?) = ClassroomUiState(
        showMonitoringNotice = (state as? ConnectionState.Connected)?.settings?.showMonitoringNotice == true,
        teachersToChoose = (state as? ConnectionState.ChoosingTeacher)?.teachers.orEmpty(),
        isConnected = state is ConnectionState.Connected,
        isHandRaised = handRaised,
        announcement = announcement,
    )

    companion object {
        /** Mais que isso por minuto é defeito ou abuso: o resto é ignorado. */
        private const val MAX_ASSIGNMENTS_PER_MINUTE = 10

        fun create(
            playgroundState: StateFlow<PlaygroundUiState>,
            scope: CoroutineScope,
            discovery: TeacherDiscovery = UdpTeacherDiscovery(),
            machine: () -> MachineInfo = MachineInfoProvider::current,
            /** Professor tem versão nova do playground para distribuir. */
            onUpdateOffer: (UpdateOffer) -> Unit = {},
            /** Enunciado do professor (já sanitizado). */
            onAssignment: (Assignment) -> Unit = {},
        ): ClassroomController? = runCatching {
            ClassroomController(ClassroomClient(discovery, scope, machine = machine), playgroundState, scope, onUpdateOffer, onAssignment)
        }.getOrNull()
    }
}
