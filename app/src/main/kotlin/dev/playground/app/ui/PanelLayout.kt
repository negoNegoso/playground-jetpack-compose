package dev.playground.app.ui

import dev.playground.designsystem.WindowWidthClass

/** Painéis da tela de trabalho do aluno que podem ser recolhidos. [EXAM] só existe durante a prova. */
enum class StudioPanel { FILES, EDITOR, PREVIEW, PROBLEMS, EXAM }

/**
 * Quais painéis estão abertos. Regra: sempre resta pelo menos um painel aberto,
 * então a tela nunca fica vazia. [exam] é o painel "Prova", que a tela só mostra com prova em andamento.
 */
data class PanelLayout(
    val files: Boolean = true,
    val editor: Boolean = true,
    val preview: Boolean = true,
    val problems: Boolean = true,
    val exam: Boolean = false,
) {
    fun isOpen(panel: StudioPanel): Boolean = when (panel) {
        StudioPanel.FILES -> files
        StudioPanel.EDITOR -> editor
        StudioPanel.PREVIEW -> preview
        StudioPanel.PROBLEMS -> problems
        StudioPanel.EXAM -> exam
    }

    /** Inverte um painel; devolve este mesmo layout se fechar o último aberto. */
    fun toggle(panel: StudioPanel): PanelLayout {
        val willOpen = !isOpen(panel)
        if (!willOpen && openCount() == 1) return this
        return set(panel, willOpen)
    }

    /** Garante o painel aberto (ex.: o aluno clicou num erro com o editor recolhido). */
    fun open(panel: StudioPanel): PanelLayout = if (isOpen(panel)) this else toggle(panel)

    /**
     * Janela estreita com prova: as abas Prova, Editor e Preview mostram um painel por vez. Deixa só
     * [panel] aberto entre os três e recolhe os arquivos, que ocupariam a largura toda.
     */
    fun showOnly(panel: StudioPanel): PanelLayout =
        COMPACT_TABS.fold(copy(files = false)) { layout, tab -> layout.set(tab, tab == panel) }

    /** Aba aberta em janela estreita com prova: a primeira aberta entre Prova, Editor e Preview. */
    val compactTab: StudioPanel get() = COMPACT_TABS.firstOrNull(::isOpen) ?: StudioPanel.EXAM

    private fun set(panel: StudioPanel, open: Boolean): PanelLayout = when (panel) {
        StudioPanel.FILES -> copy(files = open)
        StudioPanel.EDITOR -> copy(editor = open)
        StudioPanel.PREVIEW -> copy(preview = open)
        StudioPanel.PROBLEMS -> copy(problems = open)
        StudioPanel.EXAM -> copy(exam = open)
    }

    private fun openCount(): Int = StudioPanel.entries.count(::isOpen)

    companion object {
        /** Abas da janela estreita com prova, na ordem da tela. */
        val COMPACT_TABS = listOf(StudioPanel.EXAM, StudioPanel.EDITOR, StudioPanel.PREVIEW)

        /**
         * Estado inicial pela largura da janela: em janela média, arquivos começam recolhidos;
         * em janela estreita, arquivos e preview. O aluno reabre pelo botão da faixa.
         *
         * Com [exam] (prova em andamento) o painel Prova começa aberto: em janela grande ao lado do
         * editor e do preview, com os arquivos recolhidos (a largura vai para as abas das questões); em janela média, com editor e preview recolhidos; em janela estreita, sozinho na aba Prova.
         */
        fun forWidth(widthClass: WindowWidthClass, exam: Boolean = false): PanelLayout = when (widthClass) {
            WindowWidthClass.Compact ->
                if (exam) PanelLayout(files = false, editor = false, preview = false, exam = true) else PanelLayout(files = false, preview = false)
            WindowWidthClass.Medium ->
                if (exam) PanelLayout(files = false, editor = false, preview = false, exam = true) else PanelLayout(files = false)
            WindowWidthClass.Expanded -> if (exam) PanelLayout(files = false, exam = true) else PanelLayout()
        }
    }
}
