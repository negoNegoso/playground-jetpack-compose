package dev.playground.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Cores do destaque de sintaxe do editor (tokens code.*). Separadas para
 * permitir tema claro e escuro no futuro.
 */
data class AcademicCodeColors(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val annotation: Color,
    val function: Color,
) {
    companion object {
        val Light = AcademicCodeColors(
            keyword = Color(0xFF0033B3),
            string = Color(0xFF067D17),
            comment = Color(0xFF8C8C8C),
            number = Color(0xFF1750EB),
            annotation = Color(0xFF9E880D),
            function = Color(0xFF00627A),
        )
    }
}

/** Tamanho do código no editor (tokens code.size e code.lineHeight). */
object AcademicCodeText {
    val fontSize: TextUnit = 14.sp
    val lineHeight: TextUnit = 20.sp
}
