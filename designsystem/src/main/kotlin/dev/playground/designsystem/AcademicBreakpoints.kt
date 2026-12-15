package dev.playground.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Classe de largura da janela: decide quantas colunas e painéis cabem. */
enum class WindowWidthClass { Compact, Medium, Expanded }

/**
 * Breakpoints compartilhados pelas telas (critério de responsividade do projeto).
 * Compact: até 600 dp (janela estreita); Medium: até 840 dp; Expanded: acima disso.
 */
object AcademicBreakpoints {
    /** Maior largura da classe [WindowWidthClass.Compact]. */
    val CompactMax: Dp = 600.dp

    /** Maior largura da classe [WindowWidthClass.Medium]. */
    val MediumMax: Dp = 840.dp

    /** Classe de largura para uma janela (ou área) de [width]. */
    fun widthClassOf(width: Dp): WindowWidthClass = when {
        width <= CompactMax -> WindowWidthClass.Compact
        width <= MediumMax -> WindowWidthClass.Medium
        else -> WindowWidthClass.Expanded
    }
}
