package dev.playground.teacher.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import dev.playground.designsystem.components.PillTone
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
    /** Playground mais antigo que a versão que o professor tem para distribuir. */
    val isOutdated: Boolean = false,
    val isHandRaised: Boolean = false,
    /** Foto do preview do aluno (código ao vivo); null sem foto ou com o aviso desligado. */
    val thumbnail: ImageBitmap? = null,
    /** Legenda da foto: "Acompanhamento desligado", "Último preview que funcionou"... */
    val liveText: String? = null,
)
