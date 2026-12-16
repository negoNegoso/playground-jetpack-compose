package dev.playground.app.preview

import dev.playground.app.export.SaveLocationPicker
import dev.playground.app.ui.components.PreviewCapture
import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreviewImageExporterTest {
    private val dir: Path = Files.createTempDirectory("preview-image")
    private val image = BufferedImage(412, 732, BufferedImage.TYPE_INT_ARGB)
    private var asked: String? = null

    private fun chooser(answer: Path?) = SaveLocationPicker { suggested -> asked = suggested; answer }

    @Test
    fun `captura 412x732 grava PNG 412x732 em tamanho real`() = runTest {
        val target = dir.resolve("Login.png")
        val result = PreviewImageExporter(PreviewCapture { image }, chooser(target)).export("Login.png")

        assertEquals(ExportResult.Saved(target, 412, 732), result)
        assertEquals("Login.png", asked)
        val saved = ImageIO.read(target.toFile())
        assertEquals(412, saved.width)
        assertEquals(732, saved.height)
    }

    @Test
    fun `nome sem extensao ganha png`() = runTest {
        val result = PreviewImageExporter(PreviewCapture { image }, chooser(dir.resolve("Tela"))).export("Login.png")

        assertEquals(ExportResult.Saved(dir.resolve("Tela.png"), 412, 732), result)
        assertTrue(dir.resolve("Tela.png").exists())
    }

    @Test
    fun `chooser cancelado nao grava nada`() = runTest {
        val result = PreviewImageExporter(PreviewCapture { image }, chooser(null)).export("Login.png")

        assertEquals(ExportResult.Cancelled, result)
        assertEquals(0, Files.list(dir).use { it.count() })
    }

    @Test
    fun `sem preview falha sem abrir o chooser`() = runTest {
        val result = PreviewImageExporter(PreviewCapture { null }, chooser(dir.resolve("x.png"))).export("Login.png")

        assertIs<ExportResult.Failed>(result)
        assertNull(asked)
    }

    @Test
    fun `erro de disco vira Failed e nao lanca`() = runTest {
        // O "pai" do destino é um arquivo: não dá para gravar dentro dele.
        val notAFolder = dir.resolve("arquivo").also { it.writeText("x") }
        val result = PreviewImageExporter(PreviewCapture { image }, chooser(notAFolder.resolve("Login.png"))).export("Login.png")

        val failed = assertIs<ExportResult.Failed>(result)
        assertTrue(failed.message.isNotBlank())
        assertFalse(notAFolder.resolve("Login.png").exists())
    }

    @Test
    fun `nome sugerido e o arquivo aberto sem extensao com png`() {
        assertEquals("Login.png", PreviewImageExporter.suggestedName("projeto/ui/Login.kt"))
        assertEquals("Main.png", PreviewImageExporter.suggestedName("Main.kt"))
        assertEquals("preview.png", PreviewImageExporter.suggestedName(null))
    }
}
