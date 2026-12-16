package dev.playground.classroom.student

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ExamClock
import dev.playground.classroom.protocol.ExamInfo
import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.protocol.TeacherMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** O que o aluno sabe da prova em andamento. O tempo é contado a partir do que o professor mandou. */
data class ExamView(
    val examId: String,
    val title: String,
    /**
     * Questões achatadas em arquivos: `questao-N.md` com o enunciado e `questao-N/<arquivo>` para o projeto
     * da questão N (começa em 1). Provisório até a Task 8, que leva as questões para a tela de prova.
     */
    val files: Map<String, String>,
    val endsAtMillis: Long?,
    val serverNowMillis: Long,
    /** Quando o professor começou a prova, no relógio dele. Para o tempo de prova sem horário. */
    val startedAtMillis: Long,
    /** Relógio local no instante em que a última mensagem do professor chegou. */
    val receivedAtMillis: Long,
    val ended: Boolean = false,
    val receipt: TeacherMessage.ExamReceipt? = null,
    val refusal: String? = null,
    /** A conexão caiu durante a prova: uma entrega feita depois do fim vai marcada como atrasada por rede. */
    val disconnected: Boolean = false,
)

/** Estado da prova no aluno. Mensagens de outra prova são ignoradas. */
class ExamTracker(private val clock: () -> Long) {
    private val _view = MutableStateFlow<ExamView?>(null)
    val view: StateFlow<ExamView?> = _view.asStateFlow()

    fun started(info: ExamInfo) {
        // Reconectar no meio da prova: o professor manda a prova de novo, mas o comprovante já recebido continua valendo.
        val keptReceipt = _view.value?.takeIf { it.examId == info.id }?.receipt
        _view.value = ExamView(
            examId = info.id,
            title = info.title,
            // O professor é de confiança, mas o nome dos arquivos ainda passa pelas regras de segurança.
            files = AssignmentRules.sanitize(Assignment(info.title, flattened(info.questions))).files,
            endsAtMillis = info.endsAtMillis,
            serverNowMillis = info.serverNowMillis,
            startedAtMillis = info.serverNowMillis,
            receivedAtMillis = clock(),
            receipt = keptReceipt,
        )
    }

    fun extended(examId: String, endsAtMillis: Long, serverNowMillis: Long) =
        update(examId) { it.copy(endsAtMillis = endsAtMillis, serverNowMillis = serverNowMillis, receivedAtMillis = clock()) }

    fun ended(examId: String, serverNowMillis: Long) =
        update(examId) { it.copy(ended = true, serverNowMillis = serverNowMillis, receivedAtMillis = clock()) }

    /** Fim detectado aqui, sem o professor (o tempo acabou com a conexão caída). */
    fun endedLocally(examId: String) = update(examId) { it.copy(ended = true) }

    fun receipt(receipt: TeacherMessage.ExamReceipt) = update(receipt.examId) { it.copy(receipt = receipt) }

    fun refused(examId: String, reason: String) = update(examId) { it.copy(refusal = reason) }

    fun markDisconnected() = _view.update { it?.copy(disconnected = true) }

    /** Segundos que faltam, ou null se a prova não tem horário. */
    fun remainingMillis(): Long? = _view.value?.let {
        ExamClock.remainingMillis(it.endsAtMillis, it.serverNowMillis, clock() - it.receivedAtMillis)
    }

    /** Tempo de prova que já passou, no relógio do professor (vale para prova sem horário também). */
    fun elapsedMillis(): Long? = _view.value?.let {
        it.serverNowMillis + (clock() - it.receivedAtMillis) - it.startedAtMillis
    }

    /** A entrega do fim deve ir marcada como atrasada por rede: o aluno ficou sem conexão durante a prova. */
    fun lateForEnd(): Boolean = _view.value?.disconnected == true

    /** Questões como arquivos (ver [ExamView.files]). Provisório até a Task 8. */
    private fun flattened(questions: List<ExamQuestionInfo>): Map<String, String> = buildMap {
        questions.forEachIndexed { index, question ->
            val n = index + 1
            put("questao-$n.md", question.statement)
            question.project.forEach { (path, content) -> put("questao-$n/$path", content) }
        }
    }

    private fun update(examId: String, change: (ExamView) -> ExamView) {
        _view.update { v -> if (v != null && v.examId == examId) change(v) else v }
    }
}
