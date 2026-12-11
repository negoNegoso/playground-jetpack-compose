package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.teacher.update.LibraryState
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.updater.UpdateManager
import dev.playground.updater.UpdateNotice
import dev.playground.updater.source.UpdateSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.nio.file.Path

/** Liga o servidor da aula à tela do professor. */
class TeacherViewModel(
    private val server: ClassroomServer,
    scope: CoroutineScope,
    private val addresses: () -> List<String>,
    private val studentUpdates: StudentUpdatesController,
    private val selfUpdate: UpdateManager,
    private val mapper: StudentCardMapper = StudentCardMapper(),
) {
    private val serverState = MutableStateFlow<ServerUiState>(ServerUiState.Starting)

    val state: StateFlow<TeacherUiState> =
        combine(serverState, server.students, server.settings, studentUpdates.state, selfUpdate.state) {
                serverUi, students, settings, library, self ->
            val latest = (library as? LibraryState.Ready)?.version
            TeacherUiState(
                server = serverUi,
                students = students.map { mapper.map(it, latest) },
                showMonitoringNotice = settings.showMonitoringNotice,
                studentUpdate = library,
                selfUpdate = UpdateNotice.from(self),
            )
        }.stateIn(scope, SharingStarted.Eagerly, TeacherUiState())

    fun start() {
        studentUpdates.start()
        selfUpdate.checkPeriodically(UpdateSource.internet())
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

    fun downloadStudentUpdate() = studentUpdates.downloadFromInternet()

    fun importStudentUpdate(folder: Path) = studentUpdates.importFolder(folder)

    /** true: o app deve fechar para o instalador trocar os arquivos. */
    fun installSelfUpdate(): Boolean = selfUpdate.install()

    fun stop() {
        studentUpdates.stop()
        server.stop()
    }
}
