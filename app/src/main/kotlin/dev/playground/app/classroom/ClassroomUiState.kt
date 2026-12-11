package dev.playground.app.classroom

import androidx.compose.runtime.Immutable
import dev.playground.classroom.discovery.TeacherEndpoint

/** O que o playground mostra sobre a aula. */
@Immutable
data class ClassroomUiState(
    /** "Professor acompanhando": só quando conectado e o professor deixou o aviso ligado. */
    val showMonitoringNotice: Boolean = false,
    /** Mais de um professor na rede: o aluno precisa escolher. */
    val teachersToChoose: List<TeacherEndpoint> = emptyList(),
    val isConnected: Boolean = false,
    val isHandRaised: Boolean = false,
    /** Último aviso do professor, até o aluno fechar. */
    val announcement: String? = null,
)
