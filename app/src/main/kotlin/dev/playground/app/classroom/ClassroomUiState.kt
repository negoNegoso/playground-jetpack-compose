package dev.playground.app.classroom

import androidx.compose.runtime.Immutable
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.classroom.protocol.SemesterOption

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
    /** Semestres para escolher ao conectar. Vazio quando não há o que escolher ou o aluno já escolheu. */
    val semesterChoices: List<SemesterOption> = emptyList(),
    /** O professor recusou por versão diferente: mostra o aviso para atualizar (regra de mudança de protocolo). */
    val needsUpdate: Boolean = false,
)
