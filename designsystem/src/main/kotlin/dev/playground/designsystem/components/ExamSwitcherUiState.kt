package dev.playground.designsystem.components

import androidx.compose.runtime.Immutable

/** Uma aba do seletor de provas: texto pronto, a tela só desenha. */
@Immutable
data class ExamTabUiState(
    /** Id da prova: volta em `onSelect`. */
    val id: String,
    /** Título da prova, ex.: "LDDM 2026-2". */
    val title: String,
    /** Tempo curto: "42:17", "1:12:05", "Sem horário", "Encerrada" ou "Entregue". */
    val timeText: String,
    /** Chegou e o aluno ainda não abriu: mostra o ponto de "nova". */
    val isNew: Boolean = false,
)

/** Seletor das provas abertas do aluno (v3.0.0). Só existe com duas provas ou mais. */
@Immutable
data class ExamSwitcherUiState(
    /** Uma aba por prova, na ordem em que chegaram. */
    val exams: List<ExamTabUiState>,
    /** Prova mostrada na faixa e no painel Prova. */
    val selectedId: String,
)
