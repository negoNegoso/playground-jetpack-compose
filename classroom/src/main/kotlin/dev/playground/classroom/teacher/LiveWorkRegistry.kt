package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.LiveCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.ByteBuffer
import java.util.Base64

/** Foto do preview do aluno (PNG já validado). */
class PreviewImage(val png: ByteArray, val width: Int, val height: Int, val receivedAtMillis: Long) {
    override fun equals(other: Any?): Boolean =
        other is PreviewImage && width == other.width && height == other.height &&
            receivedAtMillis == other.receivedAtMillis && png.contentEquals(other.png)

    override fun hashCode(): Int = 31 * png.contentHashCode() + receivedAtMillis.hashCode()
}

/** O último código, problemas e foto de um aluno. [isStopped]: o aviso foi desligado. */
data class LiveWork(
    val code: LiveCode? = null,
    val frame: PreviewImage? = null,
    val codeAtMillis: Long? = null,
    val isStopped: Boolean = false,
)

/** Código ao vivo de cada computador, só em memória, no app do professor. */
class LiveWorkRegistry(private val clock: () -> Long = System::currentTimeMillis) {
    private val _work = MutableStateFlow<Map<String, LiveWork>>(emptyMap())
    val work: StateFlow<Map<String, LiveWork>> = _work.asStateFlow()

    fun codeChanged(id: String, code: LiveCode) = change(id) { it.copy(code = code, codeAtMillis = clock(), isStopped = false) }

    fun frameReceived(id: String, png: ByteArray, width: Int, height: Int) =
        change(id) { it.copy(frame = PreviewImage(png, width, height, clock()), isStopped = false) }

    fun stopped(id: String) = change(id) { LiveWork(isStopped = true) }

    fun forget(id: String) = _work.update { it - id }

    private fun change(id: String, transform: (LiveWork) -> LiveWork) =
        _work.update { it + (id to transform(it[id] ?: LiveWork())) }
}

/** Validação da foto que chega pela rede: qualquer máquina pode mandar qualquer coisa. */
object PreviewFrames {
    const val MAX_BYTES = 2 * 1024 * 1024
    const val MAX_SIDE = 2_000
    private val SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    /** PNG pronto para guardar, ou null se não servir (inclusive se [width]/[height] não baterem com o cabeçalho). */
    fun decode(base64: String, width: Int, height: Int): DecodedFrame? {
        if (base64.length > MAX_BYTES / 3 * 4 + 4) return null
        val bytes = runCatching { Base64.getDecoder().decode(base64) }.getOrNull() ?: return null
        if (bytes.size < 24 || bytes.size > MAX_BYTES || !bytes.copyOfRange(0, 8).contentEquals(SIGNATURE)) return null
        val header = ByteBuffer.wrap(bytes, 16, 8) // largura e altura do bloco IHDR
        if (header.int != width || header.int != height) return null
        if (width !in 1..MAX_SIDE || height !in 1..MAX_SIDE) return null
        return DecodedFrame(bytes, width, height)
    }
}

class DecodedFrame(val png: ByteArray, val width: Int, val height: Int)
