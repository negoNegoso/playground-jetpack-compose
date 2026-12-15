package dev.playground.app.classroom

import java.awt.image.BufferedImage
import java.awt.image.DataBufferInt

/**
 * Decorator de [PreviewFrameEncoder] que só codifica o PNG quando o preview mudou (PES-12).
 *
 * A foto é tirada a cada poucos segundos, mas na maior parte do tempo o preview está parado.
 * Reduzir a imagem e comparar os pixels custa uma fração do PNG; com isso o aluno não gasta CPU
 * à toa durante a aula. Não é thread-safe: use a partir de uma única corrotina.
 */
class ChangedFrameEncoder(private val maxSide: Int = PreviewFrameEncoder.MAX_WIDTH) {
    private var lastPixels: IntArray? = null
    private var lastWidth = 0

    /** PNG da foto, ou null se não há preview ou se ele está igual à última foto codificada. */
    fun encode(image: BufferedImage?): EncodedFrame? {
        val scaled = PreviewFrameEncoder.scale(image, maxSide) ?: return null
        val pixels = (scaled.raster.dataBuffer as DataBufferInt).data
        if (scaled.width == lastWidth && pixels.contentEquals(lastPixels)) return null
        val frame = PreviewFrameEncoder.toPng(scaled) ?: return null
        lastPixels = pixels
        lastWidth = scaled.width
        return frame
    }
}
