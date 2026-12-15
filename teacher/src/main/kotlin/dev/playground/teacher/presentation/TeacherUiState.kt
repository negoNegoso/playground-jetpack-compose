package dev.playground.teacher.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StudentCardUiState
import dev.playground.teacher.update.LibraryState
import dev.playground.updater.UpdateNotice

@Immutable
data class TeacherUiState(
    val server: ServerUiState = ServerUiState.Starting,
    val students: List<StudentCardUiState> = emptyList(),
    val showMonitoringNotice: Boolean = true,
    /** Versão do playground que o professor tem para distribuir na aula. */
    val studentUpdate: LibraryState = LibraryState.Empty,
    /** Atualização do próprio app do professor. */
    val selfUpdate: UpdateNotice? = null,
    /** Resultado da última ação (ex.: "Enunciado enviado para 12 alunos"). */
    val notice: String? = null,
    /** Tela de um aluno aberta (código, problemas e preview); null mostra a grade. */
    val detail: StudentDetailUiState? = null,
    /** Computadores conectados para o alvo "computadores escolhidos" ao aplicar uma prova. */
    val examComputers: List<ExamComputerChoice> = emptyList(),
) {
    val onlineCount: Int get() = students.count { it.isOnline }
    val offlineCount: Int get() = students.count { !it.isOnline }
    val raisedHandsCount: Int get() = students.count { it.isHandRaised }
}

sealed interface ServerUiState {
    data object Starting : ServerUiState

    /** [addresses]: o que o aluno digita em "Conectar à aula…" se a busca automática falhar. */
    data class Running(val addresses: List<String>) : ServerUiState

    data class Failed(val message: String) : ServerUiState
}

