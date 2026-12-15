package dev.playground.app.classroom

import dev.playground.classroom.student.ExamView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Faixa da prova no playground do aluno. Texto pronto: a tela só desenha. */
data class ExamBandUiState(
    val title: String,
    val timeText: String,
    val receiptText: String?,
    val refusal: String?,
    val canSubmitNow: Boolean,
)

/** Converte o estado da prova em textos da faixa (tempo, entrega, comprovante). */
object ExamBandMapper {
    private val hour = DateTimeFormatter.ofPattern("HH:mm")

    /** Nula sem prova. Os tempos vêm de fora (o rastreador conta a partir do professor). */
    fun map(view: ExamView?, remainingMillis: Long?, elapsedMillis: Long?): ExamBandUiState? {
        view ?: return null
        val receipt = view.receipt
        val timeText = when {
            view.ended && receipt == null -> "Prova encerrada. Entregando…"
            view.ended -> "Prova encerrada"
            view.endsAtMillis != null -> "Faltam ${mmss(remainingMillis ?: 0L)}"
            else -> "Tempo de prova ${mmss(elapsedMillis ?: 0L)} · termina quando o professor encerrar"
        }
        val receiptText = receipt?.let {
            val time = hour.format(Instant.ofEpochMilli(it.receivedAtMillis).atZone(ZoneId.systemDefault()))
            "Entregue às $time · código ${it.code}"
        }
        return ExamBandUiState(
            title = view.title,
            timeText = timeText,
            receiptText = receiptText,
            refusal = view.refusal,
            canSubmitNow = !view.ended && receipt == null,
        )
    }

    private fun mmss(millis: Long): String {
        val total = (millis / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(total / 60, total % 60)
    }
}
