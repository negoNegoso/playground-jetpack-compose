package dev.playground.app.classroom

import dev.playground.classroom.student.ExamView
import dev.playground.designsystem.components.ExamBandUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
            warning = oversizedText(view.oversized),
        )
    }

    /** "A questão 3 é grande demais…" ou "As questões 3 e 4 são grandes demais…"; nulo se tudo coube. */
    private fun oversizedText(questions: List<Int>): String? = when (questions.size) {
        0 -> null
        1 -> "A questão ${questions.single()} é grande demais para a entrega: só parte dela foi enviada."
        else -> {
            val numbers = questions.dropLast(1).joinToString(", ") + " e ${questions.last()}"
            "As questões $numbers são grandes demais para a entrega: só parte delas foi enviada."
        }
    }

    private fun mmss(millis: Long): String {
        val total = (millis / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(total / 60, total % 60)
    }
}
