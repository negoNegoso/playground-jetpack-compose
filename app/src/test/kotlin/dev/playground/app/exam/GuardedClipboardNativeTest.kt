package dev.playground.app.exam

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.NativeClipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * O menu de contexto do texto (botão direito) pergunta ao clipboard nativo se há texto para colar. O
 * GuardedClipboard não respondia (`TODO()` do Compose) e a janela do aluno caía (bug de 17/12/2026).
 */
class GuardedClipboardNativeTest {

    private val awt = java.awt.datatransfer.Clipboard("sistema")
    private val system = object : Clipboard {
        override suspend fun getClipEntry(): ClipEntry? = null
        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
        override val nativeClipboard: NativeClipboard get() = awt
    }
    private val guard = PasteGuard { true }
    private var blocked = 0
    private val native by lazy { GuardedClipboard(system, guard) { blocked++ }.nativeClipboard as java.awt.datatransfer.Clipboard }

    @Test
    fun `menu de contexto consulta o clipboard sem derrubar o app`() {
        awt.setContents(StringSelection("cola de fora"), null)

        assertFalse(native.isDataFlavorAvailable(DataFlavor.stringFlavor), "texto de fora não aparece para colar")
        assertNull(native.getContents(null))
    }

    @Test
    fun `texto copiado no proprio editor continua disponivel`() {
        native.setContents(StringSelection("fun App() {}"), null)

        assertTrue(native.isDataFlavorAvailable(DataFlavor.stringFlavor))
        assertEquals("fun App() {}", native.getData(DataFlavor.stringFlavor))
        assertEquals("fun App() {}", awt.getData(DataFlavor.stringFlavor), "a cópia chega ao sistema")
    }
}
