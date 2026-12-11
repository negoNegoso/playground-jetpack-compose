package dev.playground.teacher.presentation

import androidx.compose.runtime.Immutable
import dev.playground.designsystem.components.PillTone

@Immutable
data class TeacherUiState(
    val server: ServerUiState = ServerUiState.Starting,
    val students: List<StudentCardUiState> = emptyList(),
    val showMonitoringNotice: Boolean = true,
) {
    val onlineCount: Int get() = students.count { it.isOnline }
    val offlineCount: Int get() = students.count { !it.isOnline }
}

sealed interface ServerUiState {
    data object Starting : ServerUiState

    /** [addresses]: o que o aluno digita em "Conectar à aula…" se a busca automática falhar. */
    data class Running(val addresses: List<String>) : ServerUiState

    data class Failed(val message: String) : ServerUiState
}

/** Um card da grade: textos prontos para a tela, sem lógica na UI. */
@Immutable
data class StudentCardUiState(
    val id: String,
    val title: String,
    val subtitle: String,
    val statusText: String,
    val statusTone: PillTone,
    val presenceText: String,
    val isOnline: Boolean,
)
