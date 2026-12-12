package dev.playground.app.classroom

import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PreviewFrameEncoderTest {
    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    @Test
    fun `reduz para 640 de largura mantendo a proporcao`() {
        val frame = PreviewFrameEncoder.encode(BufferedImage(1280, 720, BufferedImage.TYPE_INT_ARGB))!!
        assertEquals(640, frame.width)
        assertEquals(360, frame.height)
        assertContentEquals(pngSignature, frame.png.copyOfRange(0, 8))
    }

    @Test
    fun `imagem pequena nao aumenta`() {
        val frame = PreviewFrameEncoder.encode(BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB))!!
        assertEquals(300 to 200, frame.width to frame.height)
    }

    @Test
    fun `preview sem tamanho nao vira foto`() {
        assertNull(PreviewFrameEncoder.encode(null))
    }

    @Test
    fun `foto alta tambem cabe na caixa de 640`() {
        val frame = PreviewFrameEncoder.encode(BufferedImage(300, 3000, BufferedImage.TYPE_INT_ARGB))!!
        assertEquals(640, frame.height)
        assertEquals(64, frame.width)
    }
}
