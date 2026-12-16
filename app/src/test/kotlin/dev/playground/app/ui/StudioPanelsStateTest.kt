package dev.playground.app.ui

import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.EditorNavigation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StudioPanelsStateTest {
    private val panels = StudioPanelsState(WindowWidthClass.Expanded)

    @Test
    fun `mudar de faixa de largura volta ao padrão da faixa`() {
        panels.toggle(StudioPanel.PREVIEW)
        panels.adaptTo(WindowWidthClass.Compact)
        assertEquals(PanelLayout.forWidth(WindowWidthClass.Compact), panels.layout)
    }

    @Test
    fun `continuar na mesma faixa mantém a escolha do aluno`() {
        panels.toggle(StudioPanel.PREVIEW)
        panels.adaptTo(WindowWidthClass.Expanded)
        assertFalse(panels.layout.preview)
    }

    @Test
    fun `reveal abre o editor recolhido`() {
        panels.toggle(StudioPanel.EDITOR)
        panels.reveal(StudioPanel.EDITOR)
        assertTrue(panels.layout.editor)
    }

    @Test
    fun `ida à linha vale só para o arquivo dela e só uma vez`() {
        val nav = EditorNavigation("A.kt", 120, id = 1)
        assertEquals(nav, panels.pendingNavigation(nav, activeTab = "A.kt"))
        assertNull(panels.pendingNavigation(nav, activeTab = "B.kt"), "outra aba não recebe a ida")
        panels.markApplied(nav)
        assertNull(panels.pendingNavigation(nav, activeTab = "A.kt"), "já aplicada não repete")
        val next = EditorNavigation("A.kt", 5, id = 2)
        assertEquals(next, panels.pendingNavigation(next, activeTab = "A.kt"))
    }

    @Test
    fun `estado novo não repete a ida à linha que já existia`() {
        val old = EditorNavigation("A.kt", 120, id = 7)
        val fresh = StudioPanelsState(WindowWidthClass.Expanded, alreadyAppliedNavigationId = old.id)
        assertNull(fresh.pendingNavigation(old, activeTab = "A.kt"))
    }

    @Test
    fun `prova comeca e termina muda o layout da faixa`() {
        val medium = StudioPanelsState(WindowWidthClass.Medium)
        medium.adaptTo(WindowWidthClass.Medium, exam = true)
        assertEquals(PanelLayout.forWidth(WindowWidthClass.Medium, exam = true), medium.layout)
        medium.adaptTo(WindowWidthClass.Medium, exam = false)
        assertEquals(PanelLayout.forWidth(WindowWidthClass.Medium), medium.layout)
    }

    @Test
    fun `em janela media abrir o projeto abre o editor e recolhe a prova`() {
        val medium = StudioPanelsState(WindowWidthClass.Medium)
        medium.adaptTo(WindowWidthClass.Medium, exam = true)
        medium.reveal(StudioPanel.EDITOR)
        assertTrue(medium.layout.editor)
        assertFalse(medium.layout.exam)
    }

    @Test
    fun `em janela grande abrir o projeto mantem a prova aberta`() {
        panels.adaptTo(WindowWidthClass.Expanded, exam = true)
        panels.toggle(StudioPanel.EDITOR)
        panels.reveal(StudioPanel.EDITOR)
        assertTrue(panels.layout.editor)
        assertTrue(panels.layout.exam)
    }

    @Test
    fun `em janela estreita ir ao codigo troca para a aba Editor`() {
        val compact = StudioPanelsState(WindowWidthClass.Compact)
        compact.adaptTo(WindowWidthClass.Compact, exam = true)
        compact.toggle(StudioPanel.FILES)
        compact.reveal(StudioPanel.EDITOR)
        assertEquals(StudioPanel.EDITOR, compact.layout.compactTab)
        assertFalse(compact.layout.files, "a árvore recolhe para o editor aparecer")
    }
}
