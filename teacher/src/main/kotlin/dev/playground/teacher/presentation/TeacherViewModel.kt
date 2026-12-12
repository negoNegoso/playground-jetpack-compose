package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.ClassroomSettings
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.teacher.update.LibraryState
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.updater.UpdateManager
import dev.playground.updater.UpdateNotice
import dev.playground.updater.source.UpdateSource
import dev.playground.teacher.assignment.AssignmentLoader
import dev.playground.updater.UpdateState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.nio.file.Path

/** Liga o servidor da aula à tela do professor. */
class TeacherViewModel(
    private val server: ClassroomServer,
    private val scope: CoroutineScope,
    private val addresses: () -> List<String>,
    private val studentUpdates: StudentUpdatesController,
    private val selfUpdate: UpdateManager,
    private val mapper: StudentCardMapper = StudentCardMapper(),
    /** Onde ler o enunciado do disco: fora da thread da tela. */
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val serverState = MutableStateFlow<ServerUiState>(ServerUiState.Starting)
    private val notice = MutableStateFlow<String?>(null)
    private var noticeJob: Job? = null
    private var sendJob: Job? = null

    /** Atualizações (dos alunos e do próprio app) juntas, para o combine abaixo continuar tipado. */
    private data class Updates(val library: LibraryState, val self: UpdateState)

    val state: StateFlow<TeacherUiState> =
        combine(
            serverState,
            server.students,
            server.settings,
            combine(studentUpdates.state, selfUpdate.state, ::Updates),
            notice,
        ) { serverUi, students, settings, updates, noticeText ->
            val latest = (updates.library as? LibraryState.Ready)?.version
            TeacherUiState(
                server = serverUi,
                students = students.map { mapper.map(it, latest) },
                showMonitoringNotice = settings.showMonitoringNotice,
                studentUpdate = updates.library,
                selfUpdate = UpdateNotice.from(updates.self),
                notice = noticeText,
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

    /** Envia o arquivo ou a pasta [path] como enunciado. [to]: um aluno, ou null para a turma. */
    fun sendAssignment(path: Path, to: String? = null) {
        if (sendJob?.isActive == true) {
            showNotice("Ainda preparando o enunciado anterior. Espere terminar para enviar outro.")
            return
        }
        showNotice("Preparando o enunciado…", autoHide = false)
        sendJob = scope.launch {
            val result = runCatching {
                val assignment = withContext(ioDispatcher) { AssignmentLoader.load(path) }
                "Enunciado \"${assignment.title}\" enviado para ${plural(server.sendAssignment(assignment, to))}."
            }.getOrElse { "Não foi possível enviar o enunciado: ${it.message}" }
            showNotice(result)
        }
    }

    fun sendAnnouncement(text: String, to: String? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        // Durante a preparação de um enunciado, o aviso fica até o resultado do envio substituí-lo.
        showNotice("Aviso enviado para ${plural(server.sendAnnouncement(trimmed, to))}.", autoHide = sendJob?.isActive != true)
    }

    fun lowerHand(studentId: String) = server.lowerHand(studentId)

    private fun plural(count: Int) = if (count == 1) "1 aluno" else "$count alunos"

    /** [autoHide] false: fica até o próximo aviso (ex.: enquanto o enunciado é preparado). */
    private fun showNotice(text: String, autoHide: Boolean = true) {
        notice.value = text
        noticeJob?.cancel()
        if (!autoHide) return
        noticeJob = scope.launch {
            delay(NOTICE_MILLIS)
            notice.value = null
        }
    }

    fun downloadStudentUpdate() = studentUpdates.downloadFromInternet()

    fun importStudentUpdate(folder: Path) = studentUpdates.importFolder(folder)

    /** true: o app deve fechar para o instalador trocar os arquivos. */
    fun installSelfUpdate(): Boolean = selfUpdate.install()

    fun stop() {
        studentUpdates.stop()
        server.stop()
    }

    private companion object {
        const val NOTICE_MILLIS = 6_000L
    }
}
