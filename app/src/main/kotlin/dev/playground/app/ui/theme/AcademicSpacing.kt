package dev.playground.app.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Espaçamentos do guia, todos múltiplos da grade de 4 dp. */
data class AcademicSpacing(
    val unit: Dp = 4.dp,
    /** Entre elementos de um mesmo componente (rótulo e campo). */
    val stackSm: Dp = 8.dp,
    /** Padding interno de cards e entre itens de lista. */
    val stackMd: Dp = 16.dp,
    /** Entre seções distintas. */
    val stackLg: Dp = 24.dp,
    /** Espaço entre painéis (cards) da tela. */
    val gutter: Dp = 16.dp,
    /** Respiro vertical de linhas de lista (12 a 16 dp no guia; 8 no desktop, mais denso). */
    val listRowVertical: Dp = 8.dp,
)
