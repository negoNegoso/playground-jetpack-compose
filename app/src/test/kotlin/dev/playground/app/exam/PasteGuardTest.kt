package dev.playground.app.exam

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import kotlinx.coroutines.runBlocking
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class)
class PasteGuardTest {

    private var examMode = true
    private val guard = PasteGuard { examMode }

    /** Clipboard falso: simula o clipboard do sistema, que qualquer app pode preencher. */
    private class FakeClipboard : Clipboard {
        var entry: ClipEntry? = null
        override suspend fun getClipEntry() = entry
        override suspend fun setClipEntry(clipEntry: ClipEntry?) { entry = clipEntry }
    }

    private val system = FakeClipboard()
    private var blockedCount = 0
    private val clipboard = GuardedClipboard(system, guard) { blockedCount++ }

    private fun text(value: String) = ClipEntry(StringSelection(value))
    private fun ClipEntry.asText() = (nativeClipEntry as Transferable).getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor)

    @Test
    fun `sem modo prova tudo pode ser colado`() {
        examMode = false
        assertTrue(guard.allowsPaste("copiado do navegador"))
    }

    @Test
    fun `no modo prova so cola o que foi copiado no playground`() = runBlocking<Unit> {
        clipboard.setClipEntry(text("val x = 1"))
        assertEquals("val x = 1", clipboard.getClipEntry()?.asText())

        system.entry = text("código do ChatGPT") // outro app escreveu no clipboard
        assertNull(clipboard.getClipEntry())
        assertEquals(1, blockedCount)
    }

    @Test
    fun `quebra de linha diferente nao conta como texto externo`() {
        guard.recordInternalCopy("a\nb")
        assertTrue(guard.allowsPaste("a\r\nb"))
    }

    @Test
    fun `conteudo que nao e texto e bloqueado`() = runBlocking<Unit> {
        system.entry = ClipEntry(object : Transferable {
            override fun getTransferDataFlavors() = emptyArray<java.awt.datatransfer.DataFlavor>()
            override fun isDataFlavorSupported(flavor: java.awt.datatransfer.DataFlavor?) = false
            override fun getTransferData(flavor: java.awt.datatransfer.DataFlavor?) = error("sem dados")
        })
        assertNull(clipboard.getClipEntry())
        assertFalse(blockedCount == 0)
    }

    @Test
    fun `copiar antes de ligar o modo prova continua valendo`() = runBlocking<Unit> {
        examMode = false
        clipboard.setClipEntry(text("fun App() {}"))
        examMode = true

        assertNotNull(clipboard.getClipEntry())
    }
}
