package dev.playground.app.classroom

import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.classroom.discovery.TeacherDiscovery
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.discovery.UdpTeacherDiscovery
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.classroom.protocol.MachineInfo
import dev.playground.classroom.student.ClassroomClient
import dev.playground.classroom.student.UpdateOffer
import dev.playground.classroom.student.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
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
) {
    val state: StateFlow<ClassroomUiState> = client.state
        .map(::toUiState)
        .stateIn(scope, SharingStarted.Eagerly, ClassroomUiState())

    init {
        scope.launch {
            runCatching {
                playgroundState.map(StudentStatusMapper::from).distinctUntilChanged().collect(client::updateStatus)
            }
        }
        scope.launch { runCatching { client.updateOffers.collect { runCatching { onUpdateOffer(it) } } } }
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

    private fun toUiState(state: ConnectionState) = ClassroomUiState(
        showMonitoringNotice = (state as? ConnectionState.Connected)?.settings?.showMonitoringNotice == true,
        teachersToChoose = (state as? ConnectionState.ChoosingTeacher)?.teachers.orEmpty(),
    )

    companion object {
        fun create(
            playgroundState: StateFlow<PlaygroundUiState>,
            scope: CoroutineScope,
            discovery: TeacherDiscovery = UdpTeacherDiscovery(),
            machine: () -> MachineInfo = MachineInfoProvider::current,
            /** Professor tem versão nova do playground para distribuir. */
            onUpdateOffer: (UpdateOffer) -> Unit = {},
        ): ClassroomController? = runCatching {
            ClassroomController(ClassroomClient(discovery, scope, machine = machine), playgroundState, scope, onUpdateOffer)
        }.getOrNull()
    }
}
