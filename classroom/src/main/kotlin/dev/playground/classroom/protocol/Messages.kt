package dev.playground.classroom.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Computador do aluno. Não pedimos credenciais: o terminal é a identidade. */
@Serializable
data class MachineInfo(
    val hostName: String,
    val userName: String,
    val operatingSystem: String,
    /** Versão do playground instalado (null rodando pelo Gradle). */
    val appVersion: String? = null,
    /** Sistema no formato dos instaladores (ex.: "windows"), para a atualização. */
    val platform: String? = null,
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
    data class Hello(
        val protocolVersion: Int,
        val machine: MachineInfo,
        val status: StudentStatus,
        val handRaised: Boolean = false,
    ) : StudentMessage

    @Serializable
    @SerialName("status")
    data class StatusChanged(val status: StudentStatus) : StudentMessage

    /** Aluno levantou (ou baixou) a mão. */
    @Serializable
    @SerialName("hand")
    data class HandChanged(val raised: Boolean) : StudentMessage

    @Serializable
    @SerialName("keep-alive")
    data object KeepAlive : StudentMessage
}

/** Mensagens que o app do professor envia ao aluno. */
@Serializable
sealed interface TeacherMessage {
    @Serializable
    @SerialName("welcome")
    data class Welcome(
        val teacherName: String,
        val settings: ClassroomSettings,
        /** Porta HTTP com a versão nova do playground, quando o professor tem uma. */
        val updatePort: Int? = null,
    ) : TeacherMessage

    /**
     * Conexão recusada. Mesmo assim leva [updatePort]: um playground antigo
     * (protocolo diferente) consegue se atualizar pelo professor.
     */
    @Serializable
    @SerialName("rejected")
    data class Rejected(val reason: String, val updatePort: Int? = null) : TeacherMessage

    /** O professor carregou uma versão nova do playground. */
    @Serializable
    @SerialName("update-available")
    data class UpdateAvailable(val updatePort: Int) : TeacherMessage

    @Serializable
    @SerialName("settings")
    data class SettingsChanged(val settings: ClassroomSettings) : TeacherMessage

    /** Enunciado: arquivos que vão para uma pasta nova no workspace do aluno. */
    @Serializable
    @SerialName("assignment")
    data class AssignmentSent(val assignment: Assignment) : TeacherMessage

    /** Aviso do professor, mostrado em destaque no playground. */
    @Serializable
    @SerialName("announcement")
    data class AnnouncementSent(val text: String) : TeacherMessage

    /** O professor atendeu: a mão do aluno abaixa. */
    @Serializable
    @SerialName("hand-lowered")
    data object HandLowered : TeacherMessage

    @Serializable
    @SerialName("keep-alive")
    data object KeepAlive : TeacherMessage
}

/**
 * Enunciado enviado pelo professor. [files] usa caminhos relativos com "/"
 * (ex.: "Main.kt", "telas/Login.kt") e o conteúdo de cada arquivo.
 */
@Serializable
data class Assignment(val title: String, val files: Map<String, String>)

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
