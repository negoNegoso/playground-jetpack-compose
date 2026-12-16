package dev.playground.app.ui

import dev.playground.designsystem.WindowWidthClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PanelLayoutTest {
    @Test
    fun `janela grande abre todos os painéis`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Expanded)
        (StudioPanel.entries - StudioPanel.EXAM).forEach { assertTrue(layout.isOpen(it), "$it deveria começar aberto") }
    }

    @Test
    fun `janela média começa só com arquivos recolhidos`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Medium)
        assertFalse(layout.isOpen(StudioPanel.FILES))
        assertTrue(layout.isOpen(StudioPanel.EDITOR))
        assertTrue(layout.isOpen(StudioPanel.PREVIEW))
        assertTrue(layout.isOpen(StudioPanel.PROBLEMS))
    }

    @Test
    fun `janela estreita começa com arquivos e preview recolhidos`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Compact)
        assertFalse(layout.isOpen(StudioPanel.FILES))
        assertFalse(layout.isOpen(StudioPanel.PREVIEW))
        assertTrue(layout.isOpen(StudioPanel.EDITOR))
        assertTrue(layout.isOpen(StudioPanel.PROBLEMS))
    }

    @Test
    fun `toggle recolhe e reabre só o painel pedido`() {
        val closed = PanelLayout().toggle(StudioPanel.PREVIEW)
        assertFalse(closed.isOpen(StudioPanel.PREVIEW))
        assertTrue(closed.isOpen(StudioPanel.FILES))
        assertTrue(closed.toggle(StudioPanel.PREVIEW).isOpen(StudioPanel.PREVIEW))
    }

    @Test
    fun `o editor também recolhe`() {
        assertFalse(PanelLayout().toggle(StudioPanel.EDITOR).isOpen(StudioPanel.EDITOR))
    }

    @Test
    fun `open reabre um painel recolhido e não mexe nos outros`() {
        val collapsed = PanelLayout(editor = false, preview = false)
        val reopened = collapsed.open(StudioPanel.EDITOR)
        assertTrue(reopened.isOpen(StudioPanel.EDITOR))
        assertFalse(reopened.isOpen(StudioPanel.PREVIEW))
        assertEquals(reopened, reopened.open(StudioPanel.EDITOR), "abrir o que já está aberto não muda nada")
    }

    @Test
    fun `nunca deixa todos os painéis recolhidos`() {
        val onlyEditor = PanelLayout(files = false, preview = false, problems = false)
        val attempt = onlyEditor.toggle(StudioPanel.EDITOR)
        assertEquals(onlyEditor, attempt, "último painel aberto não pode ser recolhido")
    }

    @Test
    fun `prova em janela grande abre a prova com editor e preview e recolhe os arquivos`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Expanded, exam = true)
        (StudioPanel.entries - StudioPanel.FILES).forEach { assertTrue(layout.isOpen(it), "$it deveria começar aberto") }
        assertFalse(layout.isOpen(StudioPanel.FILES), "a largura vai para a prova (abas das questões)")
    }

    @Test
    fun `prova em janela media abre a prova e recolhe editor e preview`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Medium, exam = true)
        assertTrue(layout.isOpen(StudioPanel.EXAM))
        assertFalse(layout.isOpen(StudioPanel.EDITOR))
        assertFalse(layout.isOpen(StudioPanel.PREVIEW))
        assertFalse(layout.isOpen(StudioPanel.FILES))
    }

    @Test
    fun `prova em janela estreita mostra so a aba Prova`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Compact, exam = true)
        assertEquals(StudioPanel.EXAM, layout.compactTab)
        assertFalse(layout.isOpen(StudioPanel.EDITOR))
        assertFalse(layout.isOpen(StudioPanel.PREVIEW))
    }

    @Test
    fun `showOnly deixa uma aba so e recolhe os arquivos`() {
        val layout = PanelLayout.forWidth(WindowWidthClass.Compact, exam = true).toggle(StudioPanel.FILES).showOnly(StudioPanel.PREVIEW)
        assertEquals(StudioPanel.PREVIEW, layout.compactTab)
        assertFalse(layout.isOpen(StudioPanel.EXAM))
        assertFalse(layout.isOpen(StudioPanel.EDITOR))
        assertFalse(layout.isOpen(StudioPanel.FILES))
    }

    @Test
    fun `sem prova o painel Prova nunca aparece`() {
        WindowWidthClass.entries.forEach { assertFalse(PanelLayout.forWidth(it).isOpen(StudioPanel.EXAM)) }
    }
}
