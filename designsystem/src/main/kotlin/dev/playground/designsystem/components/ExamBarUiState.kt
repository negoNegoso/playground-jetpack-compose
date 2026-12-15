package dev.playground.designsystem.components

/** Faixa de uma prova na tela do professor. Texto pronto: o componente só desenha. */
data class ExamBarUiState(
    val examId: String,
    val title: String,
    val timeText: String,
    val deliveriesText: String,
    val isTimed: Boolean,
    val isEnded: Boolean,
)
