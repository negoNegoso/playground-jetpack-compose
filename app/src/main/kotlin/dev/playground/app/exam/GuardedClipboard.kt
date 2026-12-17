package dev.playground.app.exam

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.NativeClipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable

/**
 * Decorator do clipboard do Compose (padrão Decorator): registra o que é copiado
 * no editor e esconde do editor o que veio de fora quando a cola está bloqueada.
 * Cobre Ctrl/Cmd+V, menu de contexto e qualquer outro caminho de colar do campo.
 */
class GuardedClipboard(
    private val delegate: Clipboard,
    private val guard: PasteGuard,
    private val onPasteBlocked: () -> Unit,
) : Clipboard {

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        clipEntry?.text()?.let(guard::recordInternalCopy)
        delegate.setClipEntry(clipEntry)
    }

    /**
     * O clipboard nativo com o mesmo bloqueio. Sem isto, o padrão do Compose é `TODO()`: o menu de contexto do
     * texto (botão direito) consulta este clipboard e a janela caía (bug de 17/12/2026).
     */
    override val nativeClipboard: NativeClipboard by lazy {
        val system = runCatching { delegate.nativeClipboard as? java.awt.datatransfer.Clipboard }.getOrNull()
            ?: java.awt.datatransfer.Clipboard("vazio")
        GuardedAwtClipboard(system, guard, onPasteBlocked)
    }

    override suspend fun getClipEntry(): ClipEntry? {
        val entry = delegate.getClipEntry() ?: return null
        val text = entry.text() ?: return blocked() // imagens, arquivos etc. nunca entram no editor
        return if (guard.allowsPaste(text)) entry else blocked()
    }

    private fun blocked(): ClipEntry? {
        onPasteBlocked()
        return null
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun ClipEntry.text(): String? {
        val transferable = nativeClipEntry as? Transferable ?: return null
        if (!transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) return null
        return runCatching { transferable.getTransferData(DataFlavor.stringFlavor) as? String }.getOrNull()
    }
}
