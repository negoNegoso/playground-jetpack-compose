package dev.playground.teacher

import dev.playground.classroom.teacher.PreviewImage
import dev.playground.teacher.presentation.PreviewImageCache
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

class PreviewImageCacheTest {
    private val cache = PreviewImageCache()

    private fun image(width: Int, at: Long): PreviewImage {
        val out = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, 2, BufferedImage.TYPE_INT_RGB), "png", out)
        return PreviewImage(out.toByteArray(), width, 2, at)
    }

    @Test
    fun `decodifica uma vez por foto`() {
        val first = image(3, at = 1)
        val bitmap = cache.bitmapOf("PC-1", first)!!
        assertEquals(3, bitmap.width)
        assertSame(bitmap, cache.bitmapOf("PC-1", first))
        assertNotSame(bitmap, cache.bitmapOf("PC-1", image(4, at = 2)))
    }

    @Test
    fun `png invalido vira null`() {
        assertNull(cache.bitmapOf("PC-1", PreviewImage(byteArrayOf(1, 2, 3), 2, 2, 1)))
    }
}
