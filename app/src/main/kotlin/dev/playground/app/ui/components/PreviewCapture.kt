package dev.playground.app.ui.components

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toAwtImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.image.BufferedImage

/** Tira uma foto do preview do aluno. null quando não há preview na tela. */
fun interface PreviewCapture {
    suspend fun capture(): BufferedImage?
}

/**
 * Foto a partir da GraphicsLayer onde o preview já é desenhado (dentro da
 * composição isolada): mostra exatamente o que o aluno vê, sem pedir ao
 * sistema permissão de gravar a tela.
 */
class GraphicsLayerPreviewCapture : PreviewCapture {
    @Volatile
    private var layer: GraphicsLayer? = null

    internal fun attach(layer: GraphicsLayer?) {
        this.layer = layer
    }

    override suspend fun capture(): BufferedImage? = withContext(Dispatchers.Main) {
        val current = layer ?: return@withContext null
        if (current.size.width <= 0 || current.size.height <= 0) return@withContext null
        current.toImageBitmap().toAwtImage()
    }
}
