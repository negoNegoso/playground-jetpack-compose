package dev.playground.teacher.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class CodeViewerLinesTest {
    @Test
    fun `numera cada linha com a largura fixa da tela`() {
        assertEquals(listOf("  1  fun a() {}", "  2  }"), CodeViewerLines.numbered("fun a() {}\n}"))
    }

    @Test
    fun `arquivo vazio mostra uma linha numerada`() {
        assertEquals(listOf("  1  "), CodeViewerLines.numbered(""))
    }

    @Test
    fun `linhas acima de 999 mantem o numero completo`() {
        val source = List(1000) { "x" }.joinToString("\n")
        assertEquals("1000  x", CodeViewerLines.numbered(source).last())
    }
}
