package dev.playground.teacher.presentation

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/** Decodifica imagens de questão em miniatura, sem carregar a imagem inteira na memória. */
object ImageThumbnails {
    /** Lado, em pixels, que a miniatura tem no mínimo antes de a subamostragem parar de reduzir. */
    const val TARGET_SIDE = 128

    /**
     * Decodifica [bytes] com subamostragem para que o maior lado fique perto de [targetSide] px.
     * Devolve nulo quando os bytes não formam uma imagem legível (cabeçalho bom e corpo quebrado, por exemplo).
     * Pesado: chame fora da thread da tela.
     */
    fun decode(bytes: ByteArray, targetSide: Int = TARGET_SIDE): BufferedImage? = runCatching {
        ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader = ImageIO.getImageReaders(input).takeIf { it.hasNext() }?.next() ?: return null
            try {
                reader.input = input
                val step = maxOf(1, maxOf(reader.getWidth(0), reader.getHeight(0)) / targetSide)
                val param = reader.defaultReadParam.apply { setSourceSubsampling(step, step, 0, 0) }
                reader.read(0, param)
            } finally {
                reader.dispose()
            }
        }
    }.getOrNull()
}
