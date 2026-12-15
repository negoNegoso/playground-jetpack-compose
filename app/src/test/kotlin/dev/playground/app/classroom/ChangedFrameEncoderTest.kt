package dev.playground.app.classroom

import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** PES-12: o aluno só gasta CPU codificando PNG quando o preview mudou. */
class ChangedFrameEncoderTest {
    private fun image(color: Color, width: Int = 1280, height: Int = 800) =
        BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply {
            createGraphics().run {
                this.color = color
                fillRect(0, 0, width, height)
                dispose()
            }
        }

    @Test
    fun `primeira foto sempre sai`() {
        assertNotNull(ChangedFrameEncoder().encode(image(Color.BLUE)))
    }

    @Test
    fun `preview igual nao codifica de novo`() {
        val encoder = ChangedFrameEncoder()
        encoder.encode(image(Color.BLUE))
        assertNull(encoder.encode(image(Color.BLUE)))
    }

    @Test
    fun `preview que mudou sai de novo`() {
        val encoder = ChangedFrameEncoder()
        encoder.encode(image(Color.BLUE))
        assertNotNull(encoder.encode(image(Color.RED)))
        assertNull(encoder.encode(image(Color.RED)))
    }

    @Test
    fun `mesmo conteudo em outro tamanho sai de novo`() {
        val encoder = ChangedFrameEncoder()
        encoder.encode(image(Color.BLUE))
        assertNotNull(encoder.encode(image(Color.BLUE, width = 800)))
    }

    @Test
    fun `sem preview nao vira foto e nao apaga a ultima`() {
        val encoder = ChangedFrameEncoder()
        encoder.encode(image(Color.BLUE))
        assertNull(encoder.encode(null))
        assertNull(encoder.encode(image(Color.BLUE)))
    }

    @Test
    fun `mede o custo de codificar e de pular`() {
        val encoder = ChangedFrameEncoder()
        val frames = listOf(image(Color.BLUE), image(Color.RED))
        repeat(WARMUP) { encoder.encode(frames[it % 2]) }
        val encodeNanos = average { encoder.encode(frames[it % 2]) }
        val skipNanos = average { encoder.encode(frames[1]) }
        println("CPU_ALUNO: codificar_ms=%.2f pular_ms=%.2f (preview 1280x800, a cada 3 s)".format(encodeNanos / 1e6, skipNanos / 1e6))
    }

    private fun average(block: (Int) -> Unit): Double {
        val start = System.nanoTime()
        repeat(RUNS) { block(it) }
        return (System.nanoTime() - start).toDouble() / RUNS
    }

    private companion object {
        const val WARMUP = 10
        const val RUNS = 20
    }
}
