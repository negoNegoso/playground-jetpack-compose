package dev.playground.classroom.teacher

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamImageStoreTest {
    private lateinit var dir: Path
    private lateinit var store: ExamImageStore

    private fun image(format: String, width: Int = 4, height: Int = 4): ByteArray {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out)
        return out.toByteArray()
    }

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("imagens-das-provas")
        store = ExamImageStore(dir.resolve("imagens"))
    }

    @AfterTest
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun guardaPngComIdTerminandoEmPngELeDeVolta() {
        val bytes = image("png")
        val id = store.put(bytes).getOrThrow()
        assertTrue(id.endsWith(".png"))
        assertContentEquals(bytes, store.read(id))
    }

    @Test
    fun jpegGanhaExtensaoJpg() {
        assertTrue(store.put(image("jpg")).getOrThrow().endsWith(".jpg"))
    }

    @Test
    fun recusaImagemInvalidaComAMensagemDasRegras() {
        val result = store.put(byteArrayOf(1, 2, 3))
        assertTrue(result.isFailure)
        assertEquals("Use uma imagem PNG ou JPEG.", result.exceptionOrNull()?.message)
    }

    @Test
    fun idInseguroNaoLeNemRemove() {
        val outside = dir.resolve("fora.png")
        Files.write(outside, image("png"))
        val ids = listOf("../fora.png", "a/b.png", "a\\b.png", "..", "", "a\u0000.png", "C:fora.png", "x.gif", "fora.png.", " a.png")
        for (id in ids) {
            assertNull(store.read(id), id)
            store.remove(id)
        }
        assertTrue(Files.exists(outside))
    }

    @Test
    fun copiaGeraIdNovoComOsMesmosBytes() {
        val bytes = image("png")
        val id = store.put(bytes).getOrThrow()
        val copy = store.copy(id).getOrThrow()
        assertNotEquals(id, copy)
        assertContentEquals(bytes, store.read(copy))
    }

    @Test
    fun copiaDeImagemInexistenteFalha() {
        assertTrue(store.copy("nao-existe.png").isFailure)
    }

    @Test
    fun removeApagaAImagem() {
        val id = store.put(image("png")).getOrThrow()
        store.remove(id)
        assertNull(store.read(id))
    }
}
