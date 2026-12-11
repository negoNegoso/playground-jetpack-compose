package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelHeader
import dev.playground.teacher.presentation.TeacherUiState
import dev.playground.teacher.ui.components.ConnectionPanel
import dev.playground.teacher.ui.components.OfflineBanner
import dev.playground.teacher.ui.components.StudentGrid
import dev.playground.teacher.ui.components.TeacherTopBar

/** Tela do professor: sem estado próprio, só desenha [state] e repassa eventos. */
@Composable
fun TeacherScreen(
    state: TeacherUiState,
    onShowNoticeChange: (Boolean) -> Unit,
    onRefreshAddresses: () -> Unit,
    onDismissStudent: (String) -> Unit,
    onDownloadStudentUpdate: () -> Unit,
    onImportStudentUpdate: () -> Unit,
    onInstallSelfUpdate: () -> Unit,
) {
    val spacing = AcademicTheme.spacing
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            TeacherTopBar(
                onlineCount = state.onlineCount,
                offlineCount = state.offlineCount,
                selfUpdate = state.selfUpdate,
                onInstallSelfUpdate = onInstallSelfUpdate,
            )
            Row(
                Modifier.weight(1f).padding(spacing.gutter),
                horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
            ) {
                PanelCard(Modifier.width(320.dp).fillMaxHeight()) {
                    ConnectionPanel(
                        server = state.server,
                        showMonitoringNotice = state.showMonitoringNotice,
                        onShowNoticeChange = onShowNoticeChange,
                        onRefreshAddresses = onRefreshAddresses,
                        studentUpdate = state.studentUpdate,
                        onDownloadUpdate = onDownloadStudentUpdate,
                        onImportUpdate = onImportStudentUpdate,
                    )
                }
                PanelCard(Modifier.weight(1f).fillMaxHeight()) {
                    PanelHeader("Computadores dos alunos")
                    if (state.offlineCount > 0) OfflineBanner(state.offlineCount, Modifier.padding(spacing.stackMd))
                    StudentGrid(state.students, onDismissStudent, Modifier.weight(1f))
                }
            }
        }
    }
}
