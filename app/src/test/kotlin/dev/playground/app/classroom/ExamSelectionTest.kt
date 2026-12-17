package dev.playground.app.classroom

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamSelectionTest {
    @Test
    fun primeiraProvaEhEscolhidaSozinhaENaoFicaNova() {
        val selection = ExamSelection().reconcile(listOf("a"))
        assertEquals("a", selection.selectedId)
        assertFalse(selection.isNew("a"))
    }

    @Test
    fun provaNovaNaoRoubaAEscolhaEFicaNovaAteAbrir() {
        val selection = ExamSelection().reconcile(listOf("a")).reconcile(listOf("a", "b"))
        assertEquals("a", selection.selectedId)
        assertTrue(selection.isNew("b"))
        val opened = selection.select("b", listOf("a", "b"))
        assertEquals("b", opened.selectedId)
        assertFalse(opened.isNew("b"))
    }

    @Test
    fun escolhidaQueSaiDaListaDaLugarAPrimeiraRestante() {
        val selection = ExamSelection().reconcile(listOf("a", "b")).select("b", listOf("a", "b")).reconcile(listOf("a", "c"))
        assertEquals("a", selection.selectedId)
        assertTrue(selection.isNew("c"))
    }

    @Test
    fun semProvaNadaFicaEscolhido() {
        assertNull(ExamSelection().reconcile(listOf("a")).reconcile(emptyList()).selectedId)
    }

    @Test
    fun escolherProvaQueNaoExisteNaoMuda() {
        val selection = ExamSelection().reconcile(listOf("a"))
        assertEquals(selection, selection.select("x", listOf("a")))
    }
}
