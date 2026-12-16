package dev.playground.classroom.protocol

import java.io.ByteArrayInputStream
import java.security.MessageDigest
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

/** Formato de imagem aceito numa questão; [extension] é a extensão do arquivo gravado. */
enum class ImageFormat(val extension: String) {
    /** PNG. */
    PNG("png"),

    /** JPEG. */
    JPEG("jpg"),
}

/** Resultado da checagem de uma imagem. */
sealed interface ImageCheck {
    /** Imagem aceita, com [format] e dimensões em pixels. */
    data class Ok(val format: ImageFormat, val width: Int, val height: Int) : ImageCheck

    /** Imagem recusada; [message] é o texto exato mostrado na interface. */
    data class Refused(val message: String) : ImageCheck
}

/** Regras da imagem de uma questão: tamanho, formato (pelos bytes) e dimensões. */
object ExamImageRules {
    /** Bytes por imagem (500 KB). */
    const val MAX_BYTES = 512_000

    /** Pixels do maior lado. */
    const val MAX_SIDE = 4096

    private const val BYTES_PER_KB = 1024

    private val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val jpegSignature = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

    private val formatRefusal = ImageCheck.Refused("Use uma imagem PNG ou JPEG.")

    /**
     * Confere [bytes] nesta ordem: tamanho, formato (assinatura) e dimensões.
     * As dimensões vêm só do cabeçalho; a imagem nunca é decodificada por inteiro.
     * Falha ao ler o cabeçalho conta como formato inválido.
     */
    fun check(bytes: ByteArray): ImageCheck {
        if (bytes.size > MAX_BYTES) return tooLarge(bytes.size.toLong())
        val format = when {
            bytes.startsWith(pngSignature) -> ImageFormat.PNG
            bytes.startsWith(jpegSignature) -> ImageFormat.JPEG
            else -> return formatRefusal
        }
        val (width, height) = readSize(bytes) ?: return formatRefusal
        if (width > MAX_SIDE || height > MAX_SIDE) {
            return ImageCheck.Refused("A imagem passa de $MAX_SIDE px de lado.")
        }
        return ImageCheck.Ok(format, width, height)
    }

    /** Recusa por tamanho para um arquivo de [sizeBytes] bytes (o tamanho real, mesmo que só parte tenha sido lida). */
    fun tooLarge(sizeBytes: Long): ImageCheck.Refused =
        ImageCheck.Refused("A imagem tem ${kilobytes(sizeBytes)} KB; o limite é ${MAX_BYTES / BYTES_PER_KB} KB. Reduza e tente de novo.")

    /** Tamanho em KB arredondado para cima: uma imagem nunca parece menor do que é (300 bytes viram 1 KB). */
    fun kilobytes(sizeBytes: Long): Long = (sizeBytes + BYTES_PER_KB - 1) / BYTES_PER_KB

    /** SHA-256 de [bytes] em hexadecimal minúsculo. */
    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private fun readSize(bytes: ByteArray): Pair<Int, Int>? = runCatching {
        // Em memória: ImageIO.createImageInputStream pode criar um arquivo temporário de cache.
        MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader = ImageIO.getImageReaders(input).takeIf { it.hasNext() }?.next() ?: return null
            try {
                reader.input = input
                reader.getWidth(0) to reader.getHeight(0)
            } finally {
                reader.dispose()
            }
        }
    }.getOrNull()
}
