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
        /** Semestre que o aluno escolheu ao conectar (etapa 4b). Nulo: "Agora não" ou versão sem semestre. */
        val semesterId: String? = null,
    ) : StudentMessage

    @Serializable
    @SerialName("status")
    data class StatusChanged(val status: StudentStatus) : StudentMessage

    /** Aluno levantou (ou baixou) a mão. */
    @Serializable
    @SerialName("hand")
    data class HandChanged(val raised: Boolean) : StudentMessage

    /** Código do projeto aberto e problemas do compilador (só com "Professor acompanhando"). */
    @Serializable
    @SerialName("code")
    data class CodeChanged(val code: LiveCode) : StudentMessage

    /** Foto do preview: PNG em base64, já reduzida. */
    @Serializable
    @SerialName("frame")
    data class PreviewFrame(val png: String, val width: Int, val height: Int) : StudentMessage

    /** Entrega da prova: os arquivos da pasta da prova. [lateByNetwork]: enviada depois do fim, por falha de rede. */
    @Serializable
    @SerialName("exam-submission")
    data class ExamSubmission(
        val examId: String,
        val files: Map<String, String>,
        val submittedAtMillis: Long,
        val lateByNetwork: Boolean,
    ) : StudentMessage

    /** O aviso foi desligado: o aluno parou de mandar código e foto. */
    @Serializable
    @SerialName("live-stopped")
    data object LiveStopped : StudentMessage

    @Serializable
    @SerialName("keep-alive")
    data object KeepAlive : StudentMessage

    /** Semestre escolhido na tela de entrada (etapa 4b). Nulo: "Agora não". */
    @Serializable
    @SerialName("semester-chosen")
    data class SemesterChosen(val semesterId: String?) : StudentMessage
}

/** Um semestre como o aluno vê na escolha: só id e nome. */
@Serializable
data class SemesterOption(val id: String, val name: String)

@Serializable
enum class DiagnosticSeverity { Error, Warning, Info }

@Serializable
data class LiveDiagnostic(
    val severity: DiagnosticSeverity,
    val message: String,
    /** Caminho relativo ao projeto. */
    val file: String? = null,
    val line: Int? = null,
    val column: Int? = null,
)

/** O que o professor vê do projeto aberto no playground. Caminhos relativos ao [project]. */
@Serializable
data class LiveCode(
    val project: String?,
    val activeFile: String?,
    val files: Map<String, String>,
    val diagnostics: List<LiveDiagnostic>,
)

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

    /** Semestres cadastrados, para a tela de escolha do aluno. */
    @Serializable
    @SerialName("semesters-available")
    data class SemestersAvailable(val semesters: List<SemesterOption>) : TeacherMessage

    /**
     * Prova começou. O aluno recebe as questões e o tempo que falta (ou nenhum, se não tem horário).
     * Logo depois chega um [ExamImage] para cada imagem citada nas questões.
     */
    @Serializable
    @SerialName("exam-started")
    data class ExamStarted(val exam: ExamInfo) : TeacherMessage

    /**
     * Uma imagem de enunciado da prova [examId], sempre depois do [ExamStarted] dela. [base64] são os bytes
     * do arquivo (PNG ou JPEG); o aluno confere com o [ImageRef] da questão antes de mostrar.
     */
    @Serializable
    @SerialName("exam-image")
    data class ExamImage(val examId: String, val imageId: String, val base64: String) : TeacherMessage

    /** Prova prorrogada: o novo fim, no relógio do professor. */
    @Serializable
    @SerialName("exam-extended")
    data class ExamExtended(val examId: String, val endsAtMillis: Long, val serverNowMillis: Long) : TeacherMessage

    /** Prova encerrada: o aluno deve entregar agora. */
    @Serializable
    @SerialName("exam-ended")
    data class ExamEnded(val examId: String, val serverNowMillis: Long) : TeacherMessage

    /** Entrega recusada (prova encerrada, outra prova, nenhuma prova). O aluno não deve reenviar. */
    @Serializable
    @SerialName("exam-refused")
    data class ExamRefused(val examId: String, val reason: String) : TeacherMessage

    /** Comprovante de uma entrega gravada no professor. */
    @Serializable
    @SerialName("exam-receipt")
    data class ExamReceipt(
        val examId: String,
        val receivedAtMillis: Long,
        val fileCount: Int,
        val code: String,
        val droppedFiles: Int,
        val lateByNetwork: Boolean,
    ) : TeacherMessage
}

/** Prova em andamento, como o aluno a recebe. [endsAtMillis] nulo: sem horário. */
@Serializable
data class ExamInfo(
    val id: String,
    val title: String,
    /** Questões na ordem da prova. */
    val questions: List<ExamQuestionInfo>,
    val endsAtMillis: Long?,
    val serverNowMillis: Long,
)

/**
 * Imagem de um enunciado, como a questão a cita: os bytes chegam numa mensagem [TeacherMessage.ExamImage]
 * própria. [bytes] é o tamanho e [sha256] o hash (hexadecimal minúsculo) para o aluno conferir o que chegou.
 */
@Serializable
data class ImageRef(val id: String, val bytes: Int, val sha256: String)

/**
 * Uma questão da prova, como o aluno a recebe. [kind] é [ESSAY] ou [PRACTICAL]; [project] são os arquivos
 * do projeto da questão (caminho para conteúdo, vazio se não tiver); [image] nulo: sem imagem.
 */
@Serializable
data class ExamQuestionInfo(
    val kind: String,
    val statement: String,
    val project: Map<String, String>,
    val image: ImageRef?,
) {
    companion object {
        /** [kind] da questão dissertativa. */
        const val ESSAY = "essay"

        /** [kind] da questão prática. */
        const val PRACTICAL = "practical"

        /** Monta a questão para a rede, com o projeto limpo por [AssignmentRules.sanitize]. */
        fun from(question: ExamQuestion, image: ImageRef?): ExamQuestionInfo = ExamQuestionInfo(
            kind = when (question) {
                is ExamQuestion.Essay -> ESSAY
                is ExamQuestion.Practical -> PRACTICAL
            },
            statement = question.statement,
            project = AssignmentRules.sanitize(Assignment("", question.project)).files,
            image = image,
        )
    }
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
