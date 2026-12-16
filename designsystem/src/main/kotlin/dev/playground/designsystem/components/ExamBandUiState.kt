package dev.playground.designsystem.components

/** Faixa da prova no playground do aluno (e na prévia do professor). Texto pronto: a tela só desenha. */
data class ExamBandUiState(
    /** Título da prova. */
    val title: String,
    /** Tempo, ex.: "Faltam 04:32" ou "Prova encerrada". */
    val timeText: String,
    /** Comprovante da entrega, ex.: "Entregue às 10:42 · código 7F3A"; nulo antes de entregar. */
    val receiptText: String?,
    /** Recusa do professor (ex.: "A prova já terminou."); nula quando não houve. */
    val refusal: String?,
    /** Mostra "Entregar agora". */
    val canSubmitNow: Boolean,
    /** Aviso sobre a entrega (ex.: questão grande demais); nulo quando não há. */
    val warning: String? = null,
)
