package dev.playground.teacher.update

import dev.playground.classroom.teacher.ClassroomServer
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.nio.file.Path

/**
 * Distribuição de versões novas do playground pela rede da aula: guarda os
 * instaladores ([library]), serve por HTTP e avisa os alunos conectados.
 */
class StudentUpdatesController(
    private val library: StudentUpdateLibrary,
    private val server: ClassroomServer,
    parentScope: CoroutineScope,
    private val fileServerFactory: (StudentUpdateLibrary) -> UpdateFileServer = { UpdateFileServer(it) },
) {
    private val scope = CoroutineScope(
        parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]) + CoroutineExceptionHandler { _, _ -> },
    )
    private var fileServer: UpdateFileServer? = null

    /** Estado da versão guardada. */
    val state: StateFlow<LibraryState> get() = library.state

    /** Sem a porta HTTP (ocupada, firewall), a aula funciona normalmente, só sem distribuir atualização. */
    fun start() {
        fileServer = runCatching { fileServerFactory(library) }.getOrNull()
        scope.launch {
            library.state.collect { if (it is LibraryState.Ready) fileServer?.let { server.offerUpdate(it.port) } }
        }
    }

    /** Botão "Baixar da internet". */
    fun downloadFromInternet() {
        scope.launch { library.downloadFromInternet() }
    }

    /** Botão "Importar pasta…". */
    fun importFolder(folder: Path) {
        scope.launch { library.importFolder(folder) }
    }

    /** Fecha o servidor HTTP de atualização ao sair do app. */
    fun stop() {
        runCatching { fileServer?.close() }
    }
}
