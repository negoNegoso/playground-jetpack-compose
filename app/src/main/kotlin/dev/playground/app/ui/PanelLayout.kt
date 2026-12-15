package dev.playground.app.ui

import dev.playground.designsystem.WindowWidthClass

/** Painéis da tela de trabalho do aluno que podem ser recolhidos. */
enum class StudioPanel { FILES, EDITOR, PREVIEW, PROBLEMS }

/**
 * Quais painéis estão abertos. Regra: sempre resta pelo menos um painel aberto,
 * então a tela nunca fica vazia.
 */
data class PanelLayout(
    val files: Boolean = true,
    val editor: Boolean = true,
    val preview: Boolean = true,
    val problems: Boolean = true,
) {
    fun isOpen(panel: StudioPanel): Boolean = when (panel) {
        StudioPanel.FILES -> files
        StudioPanel.EDITOR -> editor
        StudioPanel.PREVIEW -> preview
        StudioPanel.PROBLEMS -> problems
    }

    /** Inverte um painel; devolve este mesmo layout se fechar o último aberto. */
    fun toggle(panel: StudioPanel): PanelLayout {
        val willOpen = !isOpen(panel)
        if (!willOpen && openCount() == 1) return this
        return when (panel) {
            StudioPanel.FILES -> copy(files = willOpen)
            StudioPanel.EDITOR -> copy(editor = willOpen)
            StudioPanel.PREVIEW -> copy(preview = willOpen)
            StudioPanel.PROBLEMS -> copy(problems = willOpen)
        }
    }

    /** Garante o painel aberto (ex.: o aluno clicou num erro com o editor recolhido). */
    fun open(panel: StudioPanel): PanelLayout = if (isOpen(panel)) this else toggle(panel)

    private fun openCount(): Int = listOf(files, editor, preview, problems).count { it }

    companion object {
        /**
         * Estado inicial pela largura da janela: em janela média, arquivos começam recolhidos;
         * em janela estreita, arquivos e preview. O aluno reabre pelo botão da faixa.
         */
        fun forWidth(widthClass: WindowWidthClass): PanelLayout = when (widthClass) {
            WindowWidthClass.Compact -> PanelLayout(files = false, preview = false)
            WindowWidthClass.Medium -> PanelLayout(files = false)
            WindowWidthClass.Expanded -> PanelLayout()
        }
    }
}
