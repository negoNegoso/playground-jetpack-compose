package dev.playground.app.ui

import dev.playground.app.presentation.DiagnosticItem

/**
 * Decorador das ações da tela: quando o aluno pede para ir ao código (clica num erro
 * ou num arquivo da árvore), mostra o editor antes, caso ele esteja recolhido.
 * O resto só é repassado.
 */
class EditorRevealingActions(
    private val delegate: PlaygroundActions,
    private val isFile: (path: String) -> Boolean,
    private val revealEditor: () -> Unit,
) : PlaygroundActions by delegate {
    override fun onDiagnosticClick(item: DiagnosticItem) {
        revealEditor()
        delegate.onDiagnosticClick(item)
    }

    override fun onItemClick(path: String) {
        if (isFile(path)) revealEditor()
        delegate.onItemClick(path)
    }
}
