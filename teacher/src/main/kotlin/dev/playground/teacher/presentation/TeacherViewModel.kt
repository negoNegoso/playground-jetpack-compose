package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.teacher.ClassroomServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Liga o servidor da aula à tela do professor. */
class TeacherViewModel(
    private val server: ClassroomServer,
    scope: CoroutineScope,
    private val addresses: () -> List<String>,
    private val mapper: StudentCardMapper = StudentCardMapper(),
) {
    private val serverState = MutableStateFlow<ServerUiState>(ServerUiState.Starting)

    val state: StateFlow<TeacherUiState> =
        combine(serverState, server.students, server.settings) { serverUi, students, settings ->
            TeacherUiState(serverUi, students.map(mapper::map), settings.showMonitoringNotice)
        }.stateIn(scope, SharingStarted.Eagerly, TeacherUiState())

    fun start() {
        serverState.value = runCatching { server.start() }.fold(
            onSuccess = { ServerUiState.Running(addresses()) },
            onFailure = {
                ServerUiState.Failed(
                    "Não foi possível abrir a porta da aula (${it.message}). " +
                        "Feche outra janela do Playground Professor e abra de novo.",
                )
            },
        )
    }

    fun refreshAddresses() {
        if (serverState.value is ServerUiState.Running) serverState.value = ServerUiState.Running(addresses())
    }

    fun setShowMonitoringNotice(show: Boolean) = server.updateSettings(ClassroomSettings(showMonitoringNotice = show))

    fun dismiss(studentId: String) = server.registry.dismiss(studentId)

    fun stop() = server.stop()
}
