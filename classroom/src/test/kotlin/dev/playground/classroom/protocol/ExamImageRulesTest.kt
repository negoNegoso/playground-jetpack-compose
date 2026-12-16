package dev.playground.classroom.protocol

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExamImageRulesTest {
    private fun encode(width: Int, height: Int, format: String): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        return ByteArrayOutputStream().also { check(ImageIO.write(image, format, it)) }.toByteArray()
    }

    private fun refusedMessage(bytes: ByteArray) = (ExamImageRules.check(bytes) as ImageCheck.Refused).message

    @Test
    fun pngValidoEhAceito() {
        assertEquals(ImageCheck.Ok(ImageFormat.PNG, 10, 10), ExamImageRules.check(encode(10, 10, "png")))
    }

    @Test
    fun jpegValidoEhAceito() {
        assertEquals(ImageCheck.Ok(ImageFormat.JPEG, 12, 8), ExamImageRules.check(encode(12, 8, "jpg")))
    }

    @Test
    fun gifEhRecusadoPeloFormato() {
        assertEquals("Use uma imagem PNG ou JPEG.", refusedMessage(encode(10, 10, "gif")))
    }

    @Test
    fun textoComExtensaoPngEhRecusadoPeloFormato() {
        assertEquals("Use uma imagem PNG ou JPEG.", refusedMessage("isto não é um png".toByteArray()))
    }

    @Test
    fun assinaturaValidaComCabecalhoQuebradoEhRecusadaPeloFormato() {
        val truncated = encode(10, 10, "png").copyOf(12)
        assertEquals("Use uma imagem PNG ou JPEG.", refusedMessage(truncated))
    }

    @Test
    fun maisDe512000BytesEhRecusadoPeloTamanho() {
        assertEquals(
            "A imagem tem 501 KB; o limite é 500 KB. Reduza e tente de novo.",
            refusedMessage(ByteArray(512_001)),
        )
    }

    @Test
    fun exatamente512000BytesNaoEhRecusadoPeloTamanho() {
        assertEquals("Use uma imagem PNG ou JPEG.", refusedMessage(ByteArray(512_000)))
    }

    @Test
    fun tamanhoVemAntesDoFormato() {
        // 512 001 bytes de lixo: o texto é de tamanho, não de formato.
        assertTrue(refusedMessage(ByteArray(512_001)).startsWith("A imagem tem"))
    }

    @Test
    fun ladoDe5000PxEhRecusado() {
        assertEquals("A imagem passa de 4096 px de lado.", refusedMessage(encode(5000, 1, "png")))
    }

    @Test
    fun ladoDe4096PxEhAceito() {
        assertEquals(ImageCheck.Ok(ImageFormat.PNG, 4096, 1), ExamImageRules.check(encode(4096, 1, "png")))
    }

    @Test
    fun sha256DeAbc() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ExamImageRules.sha256("abc".toByteArray()),
        )
    }

    /** Achado 6 da revisão final: KB arredondado para cima, igual em todo lugar. */
    @Test
    fun kilobytesArredondaParaCima() {
        assertEquals(listOf(0L, 1L, 1L, 2L, 500L), listOf(0L, 300L, 1024L, 1025L, 512_000L).map(ExamImageRules::kilobytes))
    }
}
