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

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Playground Professor",
        state = rememberWindowState(width = 1280.dp, height = 820.dp),
    ) {
        val scope = rememberCoroutineScope()
        val viewModel = remember {
            val teacherName = MachineInfoProvider.current().let { "${it.userName} (${it.hostName})" }
            TeacherViewModel(ClassroomServer(teacherName, scope), scope, LocalAddresses::current).also { it.start() }
        }
        DisposableEffect(viewModel) { onDispose { viewModel.stop() } }
        val state by viewModel.state.collectAsState()

        AcademicTheme {
            TeacherScreen(
                state = state,
                onShowNoticeChange = viewModel::setShowMonitoringNotice,
                onRefreshAddresses = viewModel::refreshAddresses,
                onDismissStudent = viewModel::dismiss,
            )
        }
    }
}
