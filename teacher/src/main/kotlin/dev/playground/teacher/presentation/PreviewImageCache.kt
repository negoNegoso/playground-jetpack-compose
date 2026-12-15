package dev.playground.teacher.presentation

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.playground.classroom.teacher.PreviewImage
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

/**
 * Converte a foto de cada aluno uma vez só (e só a última): com 40 alunos
 * mandando foto a cada poucos segundos, decodificar de novo a cada
 * recomposição pesaria na tela do professor.
 */
class PreviewImageCache {
    private class Entry(val image: PreviewImage, val bitmap: ImageBitmap?)

    private val entries = ConcurrentHashMap<String, Entry>()

    /** Imagem pronta para a tela; só decodifica quando chega uma foto nova. null se o PNG for inválido. */
    fun bitmapOf(studentId: String, image: PreviewImage): ImageBitmap? {
        entries[studentId]?.takeIf { it.image === image }?.let { return it.bitmap }
        val bitmap = runCatching { ImageIO.read(ByteArrayInputStream(image.png))?.toComposeImageBitmap() }.getOrNull()
        entries[studentId] = Entry(image, bitmap)
        return bitmap
    }

    /** Esquece quem saiu da lista. */
    fun retainOnly(studentIds: Set<String>) {
        entries.keys.retainAll(studentIds)
    }
}
