package dev.playground.app.editor

import dev.playground.designsystem.components.KotlinSyntaxHighlighter
import dev.playground.designsystem.AcademicCodeColors

import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinSyntaxHighlighterTest {

    private val palette = AcademicCodeColors.Light
    private val highlighter = KotlinSyntaxHighlighter(palette)

    private fun colorAt(text: String, token: String) =
        highlighter.highlight(text).spanStyles.first { text.indexOf(token) in it.start until it.end }.item.color

    @Test
    fun `colore palavras-chave, strings, anotacoes e comentarios`() {
        val code = "@Composable\nfun App() { val x = \"oi\" } // fim"

        assertEquals(palette.annotation, colorAt(code, "@Composable"))
        assertEquals(palette.keyword, colorAt(code, "val"))
        assertEquals(palette.string, colorAt(code, "\"oi\""))
        assertEquals(palette.comment, colorAt(code, "// fim"))
    }

    @Test
    fun `palavra-chave dentro de string continua cor de string`() {
        val code = "val s = \"fun val\""

        assertEquals(palette.string, colorAt(code, "fun val"))
    }
}
