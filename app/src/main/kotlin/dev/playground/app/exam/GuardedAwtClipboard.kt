package dev.playground.app.exam

import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.ClipboardOwner
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable

/**
 * O clipboard nativo (AWT) visto pelo editor, com o mesmo bloqueio do [GuardedClipboard] (padrão Decorator).
 *
 * O menu de contexto do texto (botão direito) consulta este clipboard direto para saber se mostra "Colar".
 * Texto de fora não aparece (o menu nem oferece colar); o que foi copiado no próprio editor aparece.
 */
class GuardedAwtClipboard(
    private val delegate: Clipboard,
    private val guard: PasteGuard,
    private val onPasteBlocked: () -> Unit,
) : Clipboard("playground") {

    @Synchronized
    override fun setContents(contents: Transferable?, owner: ClipboardOwner?) {
        contents?.text()?.let(guard::recordInternalCopy)
        delegate.setContents(contents, owner)
    }

    /** Só o que pode ser colado: texto copiado no editor (ou tudo, fora do modo prova). */
    @Synchronized
    override fun getContents(requestor: Any?): Transferable? {
        val contents = runCatching { delegate.getContents(requestor) }.getOrNull() ?: return null
        val text = contents.text() ?: return null
        return contents.takeIf { guard.allowsPaste(text) }
    }

    override fun getAvailableDataFlavors(): Array<DataFlavor> = getContents(null)?.transferDataFlavors ?: emptyArray()

    override fun isDataFlavorAvailable(flavor: DataFlavor): Boolean = getContents(null)?.isDataFlavorSupported(flavor) == true

    override fun getData(flavor: DataFlavor): Any {
        val contents = getContents(null)
        if (contents == null) {
            onPasteBlocked()
            throw java.awt.datatransfer.UnsupportedFlavorException(flavor)
        }
        return contents.getTransferData(flavor)
    }

    private fun Transferable.text(): String? {
        if (!isDataFlavorSupported(DataFlavor.stringFlavor)) return null
        return runCatching { getTransferData(DataFlavor.stringFlavor) as? String }.getOrNull()
    }
}
