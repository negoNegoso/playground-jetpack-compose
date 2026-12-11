package dev.playground.app.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Cores do destaque de sintaxe; separadas para permitir tema claro/escuro. */
data class SyntaxPalette(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val annotation: Color,
    val function: Color,
) {
    companion object {
        val Light = SyntaxPalette(
            keyword = Color(0xFF0033B3),
            string = Color(0xFF067D17),
            comment = Color(0xFF8C8C8C),
            number = Color(0xFF1750EB),
            annotation = Color(0xFF9E880D),
            function = Color(0xFF00627A),
        )
    }
}

/**
 * Destaque léxico simples, baseado em expressões regulares. Não substitui um
 * parser, mas é rápido e suficiente para leitura de código em aula.
 */
class KotlinSyntaxHighlighter(private val palette: SyntaxPalette = SyntaxPalette.Light) {

    private enum class Kind { COMMENT, STRING, ANNOTATION, KEYWORD, NUMBER, FUNCTION }

    private val tokens: List<Pair<Kind, Regex>> = listOf(
        Kind.COMMENT to Regex("""//[^\n]*|/\*[\s\S]*?(\*/|$)"""),
        Kind.STRING to Regex("\"\"\"[\\s\\S]*?(\"\"\"|$)|\"(\\\\.|[^\"\\\\\\n])*\"?|'(\\\\.|[^'\\\\\\n])'"),
        Kind.ANNOTATION to Regex("""@[A-Za-z_][A-Za-z0-9_]*"""),
        Kind.KEYWORD to Regex("""\b(${KEYWORDS.joinToString("|")})\b"""),
        Kind.NUMBER to Regex("""\b(0[xX][0-9a-fA-F_]+|\d[\d_]*(\.\d+)?[fFL]?)\b"""),
        Kind.FUNCTION to Regex("""\b[A-Za-z_][A-Za-z0-9_]*(?=\s*[({])"""),
    )

    fun highlight(text: String): AnnotatedString = buildAnnotatedString {
        append(text)
        val taken = BooleanArray(text.length)
        // Ordem importa: comentários e strings "escondem" o que está dentro deles.
        tokens.forEach { (kind, regex) ->
            regex.findAll(text).forEach { match ->
                val range = match.range
                if (range.isEmpty() || range.any { taken[it] }) return@forEach
                range.forEach { taken[it] = true }
                addStyle(styleFor(kind), range.first, range.last + 1)
            }
        }
    }

    private fun styleFor(kind: Kind): SpanStyle = when (kind) {
        Kind.COMMENT -> SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic)
        Kind.STRING -> SpanStyle(color = palette.string)
        Kind.ANNOTATION -> SpanStyle(color = palette.annotation)
        Kind.KEYWORD -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold)
        Kind.NUMBER -> SpanStyle(color = palette.number)
        Kind.FUNCTION -> SpanStyle(color = palette.function)
    }

    /** Adaptador para o BasicTextField: só muda as cores, sem alterar posições. */
    fun asVisualTransformation() = VisualTransformation { text ->
        TransformedText(highlight(text.text), OffsetMapping.Identity)
    }

    private companion object {
        val KEYWORDS = listOf(
            "package", "import", "fun", "val", "var", "class", "object", "interface", "data", "sealed",
            "enum", "private", "public", "internal", "protected", "override", "open", "abstract",
            "return", "if", "else", "when", "for", "while", "do", "in", "is", "as", "by", "null",
            "true", "false", "this", "super", "try", "catch", "finally", "throw", "companion",
            "const", "lateinit", "suspend", "inline", "typealias", "break", "continue",
        )
    }
}
