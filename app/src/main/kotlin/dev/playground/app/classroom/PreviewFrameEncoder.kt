package dev.playground.app.classroom

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/** PNG já reduzido, pronto para ir ao professor. */
class EncodedFrame(val png: ByteArray, val width: Int, val height: Int)

/** Reduz a foto do preview (nunca aumenta) e codifica em PNG. */
object PreviewFrameEncoder {
    /** Largura máxima da foto enviada ao professor. */
    const val MAX_WIDTH = 640

    /** Cabe numa caixa de [maxSide] x [maxSide] (proporção mantida, nunca aumenta). */
    fun encode(image: BufferedImage?, maxSide: Int = MAX_WIDTH): EncodedFrame? = scale(image, maxSide)?.let(::toPng)

    /** Cópia reduzida (RGB, fundo branco) que cabe em [maxSide] x [maxSide]; null sem imagem. */
    fun scale(image: BufferedImage?, maxSide: Int = MAX_WIDTH): BufferedImage? {
        if (image == null || image.width <= 0 || image.height <= 0) return null
        val scale = minOf(1.0, maxSide.toDouble() / image.width, maxSide.toDouble() / image.height)
        val width = (image.width * scale).roundToInt().coerceAtLeast(1)
        val height = (image.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val graphics = scaled.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            graphics.color = java.awt.Color.WHITE
            graphics.fillRect(0, 0, width, height)
            graphics.drawImage(image, 0, 0, width, height, null)
        } finally {
            graphics.dispose()
        }
        return scaled
    }

    /** Codifica em PNG uma imagem já reduzida por [scale]. */
    fun toPng(scaled: BufferedImage): EncodedFrame? {
        val out = ByteArrayOutputStream()
        if (!ImageIO.write(scaled, "png", out)) return null
        return EncodedFrame(out.toByteArray(), scaled.width, scaled.height)
    }
}
