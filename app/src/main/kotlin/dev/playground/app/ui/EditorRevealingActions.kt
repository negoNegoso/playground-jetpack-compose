package dev.playground.app.ui

import dev.playground.app.examples.Example
import dev.playground.app.presentation.DiagnosticItem

/**
 * Decorador das ações da tela: quando o aluno pede para ir ao código, mostra o editor
 * antes, caso ele esteja recolhido. Vale para clicar num erro que tem arquivo e linha,
 * clicar num arquivo da árvore, criar um arquivo e escolher um exemplo. O resto só é repassado.
 */
class EditorRevealingActions(
    private val delegate: PlaygroundActions,
    private val isFile: (path: String) -> Boolean,
    private val revealEditor: () -> Unit,
) : PlaygroundActions by delegate {
    override fun onDiagnosticClick(item: DiagnosticItem) {
        // Sem arquivo ou linha, o ViewModel não navega: abrir o editor não levaria a lugar nenhum.
        if (item.workspacePath != null && item.diagnostic.line != null) revealEditor()
        delegate.onDiagnosticClick(item)
    }

    override fun onItemClick(path: String) {
        if (isFile(path)) revealEditor()
        delegate.onItemClick(path)
    }

    override fun createFile(name: String): String? =
        delegate.createFile(name).also { error -> if (error == null) revealEditor() }

    override fun onExampleSelected(example: Example) {
        revealEditor()
        delegate.onExampleSelected(example)
    }
}
