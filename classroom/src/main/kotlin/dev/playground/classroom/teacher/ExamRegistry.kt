package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ReceiptCode
import dev.playground.classroom.protocol.StudentMessage
import dev.playground.classroom.protocol.TeacherMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/** Uma entrega já aceita: o que foi gravado e o que o aluno recebe de volta. */
data class Delivery(
    val files: Map<String, String>,
    val code: String,
    val submittedAtMillis: Long,
    val receivedAtMillis: Long,
    val lateByNetwork: Boolean,
    val droppedFiles: Int,
)

/** A prova em andamento (ou já encerrada, para receber entregas atrasadas por rede). [endsAtMillis] nulo: sem horário. */
data class ExamRun(
    val id: String,
    val title: String,
    val files: Map<String, String>,
    val startedAtMillis: Long,
    val endsAtMillis: Long?,
    val ended: Boolean = false,
    /** Última entrega de cada computador. */
    val deliveries: Map<String, Delivery> = emptyMap(),
)

sealed interface SubmitResult {
    data class Accepted(val delivery: Delivery, val receipt: TeacherMessage.ExamReceipt, val isDuplicate: Boolean) : SubmitResult
    data class Refused(val reason: String) : SubmitResult
}

/** Uma prova por vez na turma (etapa 4a). O relógio é o do professor: é dele que os alunos recebem o fim. */
class ExamRegistry(private val clock: () -> Long = System::currentTimeMillis) {
    private val _current = MutableStateFlow<ExamRun?>(null)
    val current: StateFlow<ExamRun?> = _current.asStateFlow()

    /** Inicia a prova. Falso se já há uma rodando ou se a duração está fora de 5 a 360 minutos. */
    @Synchronized
    fun start(title: String, files: Map<String, String>, durationMinutes: Int?): Boolean {
        val running = _current.value
        if (running != null && !running.ended) return false
        if (durationMinutes != null && durationMinutes !in MIN_MINUTES..MAX_MINUTES) return false
        val now = clock()
        val assignment = AssignmentRules.sanitize(Assignment(title, files))
        _current.value = ExamRun(
            id = UUID.randomUUID().toString().take(8),
            title = assignment.title,
            files = assignment.files,
            startedAtMillis = now,
            endsAtMillis = durationMinutes?.let { now + it * 60_000L },
        )
        return true
    }

    /** Prorroga a prova com horário, para todos. Falso sem prova com horário em andamento. */
    @Synchronized
    fun extend(minutes: Int): Boolean {
        val run = _current.value ?: return false
        val end = run.endsAtMillis ?: return false
        if (run.ended || minutes !in 1..MAX_EXTENSION_MINUTES) return false
        _current.update { it?.copy(endsAtMillis = end + minutes * 60_000L) }
        return true
    }

    /** Encerra a prova agora (com ou sem horário). Falso se não há prova em andamento. */
    @Synchronized
    fun end(): Boolean {
        val run = _current.value ?: return false
        if (run.ended) return false
        _current.update { it?.copy(ended = true) }
        return true
    }

    /** Encerra sozinha a prova com horário que chegou ao fim. Chamar periodicamente. */
    @Synchronized
    fun expireIfDue() {
        val run = _current.value ?: return
        val end = run.endsAtMillis ?: return
        if (!run.ended && clock() >= end) _current.update { it?.copy(ended = true) }
    }

    /**
     * Grava a entrega do computador. Entrega depois do fim só entra se veio marcada como atrasada por rede.
     * Reenvio com o mesmo conteúdo devolve o comprovante anterior, sem gravar de novo.
     */
    @Synchronized
    fun recordSubmission(computer: String, submission: StudentMessage.ExamSubmission): SubmitResult {
        expireIfDue()
        val run = _current.value ?: return SubmitResult.Refused("Nenhuma prova em andamento.")
        if (submission.examId != run.id) return SubmitResult.Refused("Entrega de outra prova.")
        if (run.ended && !submission.lateByNetwork) return SubmitResult.Refused("A prova já terminou.")

        val kept = AssignmentRules.sanitize(Assignment(run.title, submission.files)).files
        val dropped = submission.files.size - kept.size
        val code = ReceiptCode.of(kept)
        val existing = run.deliveries[computer]
        if (existing != null && existing.code == code) {
            return SubmitResult.Accepted(existing, receiptOf(run.id, existing), isDuplicate = true)
        }

        val now = clock()
        val delivery = Delivery(
            files = kept,
            code = code,
            submittedAtMillis = submission.submittedAtMillis,
            receivedAtMillis = now,
            lateByNetwork = submission.lateByNetwork,
            droppedFiles = dropped,
        )
        _current.update { it?.copy(deliveries = it.deliveries + (computer to delivery)) }
        return SubmitResult.Accepted(delivery, receiptOf(run.id, delivery), isDuplicate = false)
    }

    private fun receiptOf(examId: String, delivery: Delivery) = TeacherMessage.ExamReceipt(
        examId = examId,
        receivedAtMillis = delivery.receivedAtMillis,
        fileCount = delivery.files.size,
        code = delivery.code,
        droppedFiles = delivery.droppedFiles,
        lateByNetwork = delivery.lateByNetwork,
    )

    companion object {
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 360
        const val MAX_EXTENSION_MINUTES = 60
    }
}
