package dev.playground.app.editor

import kotlin.test.Test
import kotlin.test.assertEquals

class EditorTabsTest {

    private val tabs = EditorTabs().open("a/A.kt").open("a/B.kt").open("C.kt")

    @Test
    fun `fechar a aba ativa ativa a vizinha`() {
        val result = tabs.open("a/B.kt").close("a/B.kt")

        assertEquals(listOf("a/A.kt", "C.kt"), result.open)
        assertEquals("C.kt", result.active)
    }

    @Test
    fun `renomear pasta atualiza as abas dentro dela`() {
        val result = tabs.renamed("a", "b")

        assertEquals(listOf("b/A.kt", "b/B.kt", "C.kt"), result.open)
        assertEquals("C.kt", result.active)
    }

    @Test
    fun `excluir pasta fecha as abas dentro dela`() {
        assertEquals(listOf("C.kt"), tabs.removedUnder("a").open)
    }

    @Test
    fun `abas com mesmo nome mostram a pasta`() {
        val labels = dev.playground.app.ui.components.tabLabels(listOf("a/Main.kt", "b/Main.kt", "C.kt"))

        assertEquals(listOf("Main.kt · a", "Main.kt · b", "C.kt"), labels.values.toList())
    }
}
