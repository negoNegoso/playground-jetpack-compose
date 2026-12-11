package dev.playground.classroom.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Computador do aluno. Não pedimos credenciais: o terminal é a identidade. */
@Serializable
data class MachineInfo(
    val hostName: String,
    val userName: String,
    val operatingSystem: String,
)

/** Estado do código do aluno, resumido para o painel do professor. */
@Serializable
enum class CompileStatus { Idle, Compiling, Success, Errors, MissingEntry, RuntimeError }

@Serializable
data class StudentStatus(
    val compile: CompileStatus = CompileStatus.Idle,
    val errorCount: Int = 0,
    /** Projeto (pasta) aberto no playground; null para a raiz. */
    val project: String? = null,
)

/** Configurações que o professor controla e envia para todos os alunos. */
@Serializable
data class ClassroomSettings(
    /** Mostrar "Professor acompanhando" na tela do aluno. */
    val showMonitoringNotice: Boolean = true,
)

/** Mensagens que o playground do aluno envia ao professor. */
@Serializable
sealed interface StudentMessage {
    @Serializable
    @SerialName("hello")
    data class Hello(val protocolVersion: Int, val machine: MachineInfo, val status: StudentStatus) : StudentMessage

    @Serializable
    @SerialName("status")
    data class StatusChanged(val status: StudentStatus) : StudentMessage

    @Serializable
    @SerialName("keep-alive")
    data object KeepAlive : StudentMessage
}

/** Mensagens que o app do professor envia ao aluno. */
@Serializable
sealed interface TeacherMessage {
    @Serializable
    @SerialName("welcome")
    data class Welcome(val teacherName: String, val settings: ClassroomSettings) : TeacherMessage

    @Serializable
    @SerialName("rejected")
    data class Rejected(val reason: String) : TeacherMessage

    @Serializable
    @SerialName("settings")
    data class SettingsChanged(val settings: ClassroomSettings) : TeacherMessage

    @Serializable
    @SerialName("keep-alive")
    data object KeepAlive : TeacherMessage
}

/** Pergunta que o aluno espalha na rede (broadcast) para achar professores. */
@Serializable
data class DiscoveryRequest(val service: String = ClassroomProtocol.SERVICE, val protocolVersion: Int = ClassroomProtocol.VERSION)

/** Resposta do professor, direto para quem perguntou. */
@Serializable
data class DiscoveryResponse(
    val service: String = ClassroomProtocol.SERVICE,
    val protocolVersion: Int = ClassroomProtocol.VERSION,
    val teacherName: String,
    val tcpPort: Int,
)
