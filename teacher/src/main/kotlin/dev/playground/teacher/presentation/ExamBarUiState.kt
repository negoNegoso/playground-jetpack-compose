package dev.playground.teacher.presentation

import dev.playground.classroom.teacher.ExamRun

/** Faixa da prova na tela do professor. Texto pronto: a tela só desenha. */
data class ExamBarUiState(
    val examId: String,
    val title: String,
    val timeText: String,
    val deliveriesText: String,
    val isTimed: Boolean,
    val isEnded: Boolean,
)

object ExamBarMapper {
    /** Nulo sem prova. [nowMillis] vem de fora para o mapa ser puro e testável. */
    fun map(run: ExamRun?, nowMillis: Long, connectedCount: Int): ExamBarUiState? {
        run ?: return null
        val end = run.endsAtMillis
        val timed = end != null
        val timeText = when {
            run.ended -> "Prova encerrada"
            end != null -> "Faltam ${mmss(end - nowMillis)}"
            else -> "Tempo de prova ${mmss(nowMillis - run.startedAtMillis)} · termina quando o professor encerrar"
        }
        return ExamBarUiState(
            examId = run.id,
            title = run.title,
            timeText = timeText,
            deliveriesText = "Entregas: ${run.deliveries.size} de $connectedCount conectados",
            isTimed = timed,
            isEnded = run.ended,
        )
    }

    private fun mmss(millis: Long): String {
        val total = (millis / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(total / 60, total % 60)
    }
}
