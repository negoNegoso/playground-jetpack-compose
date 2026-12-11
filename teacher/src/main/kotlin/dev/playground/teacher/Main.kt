package dev.playground.teacher

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.playground.classroom.machine.MachineInfoProvider
import dev.playground.classroom.teacher.ClassroomServer
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.network.LocalAddresses
import dev.playground.teacher.presentation.TeacherViewModel
import dev.playground.teacher.ui.TeacherScreen
import dev.playground.teacher.update.StudentUpdateLibrary
import dev.playground.teacher.update.StudentUpdatesController
import dev.playground.teacher.update.SwingFolderPicker
import dev.playground.updater.AppId
import dev.playground.updater.UpdateManagers
import java.nio.file.Path

/** Pasta do app do professor (instaladores guardados para a aula, downloads). */
private val dataDir: Path = Path.of(System.getProperty("user.home"), ".playground-professor")

fun main() = application {
    var viewModelRef: TeacherViewModel? = null
    Window(
        // Atualização baixada e pronta é instalada ao fechar.
        onCloseRequest = { viewModelRef?.installSelfUpdate(); exitApplication() },
        title = "Playground Professor",
        state = rememberWindowState(width = 1280.dp, height = 820.dp),
    ) {
        val scope = rememberCoroutineScope()
        val viewModel = remember {
            val teacherName = MachineInfoProvider.current().let { "${it.userName} (${it.hostName})" }
            val server = ClassroomServer(teacherName, scope)
            TeacherViewModel(
                server = server,
                scope = scope,
                addresses = LocalAddresses::current,
                studentUpdates = StudentUpdatesController(StudentUpdateLibrary(dataDir.resolve("playground-alunos")), server, scope),
                selfUpdate = UpdateManagers.forThisMachine(AppId.Teacher, dataDir.resolve("atualizacao-professor"), scope),
            ).also { it.start() }
        }
        viewModelRef = viewModel
        val folderPicker = remember { SwingFolderPicker(window) }
        DisposableEffect(viewModel) { onDispose { viewModel.stop() } }
        val state by viewModel.state.collectAsState()

        AcademicTheme {
            TeacherScreen(
                state = state,
                onShowNoticeChange = viewModel::setShowMonitoringNotice,
                onRefreshAddresses = viewModel::refreshAddresses,
                onDismissStudent = viewModel::dismiss,
                onDownloadStudentUpdate = viewModel::downloadStudentUpdate,
                onImportStudentUpdate = { folderPicker.pick()?.let(viewModel::importStudentUpdate) },
                onInstallSelfUpdate = { if (viewModel.installSelfUpdate()) exitApplication() },
            )
        }
    }
}
