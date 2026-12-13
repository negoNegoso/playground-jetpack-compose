package dev.playground.classroom.student

import dev.playground.classroom.protocol.ClassroomProtocol
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path

/** Entrega ainda sem comprovante. Fica em disco até o professor confirmar, mesmo se o playground fechar. */
@Serializable
data class PendingEntry(
    val examId: String,
    val files: Map<String, String>,
    val submittedAtMillis: Long,
    val lateByNetwork: Boolean,
)

/** Entregas pendentes do aluno, uma por prova. Falha de disco nunca lança para fora. */
class PendingDelivery(private val dir: Path) {
    fun save(examId: String, files: Map<String, String>, submittedAtMillis: Long, lateByNetwork: Boolean): Result<Unit> = runCatching {
        Files.createDirectories(dir)
        val entry = PendingEntry(examId, files, submittedAtMillis, lateByNetwork)
        Files.writeString(fileOf(examId), ClassroomProtocol.json.encodeToString(PendingEntry.serializer(), entry))
    }

    fun all(): List<PendingEntry> = runCatching {
        if (!Files.isDirectory(dir)) return@runCatching emptyList()
        Files.list(dir).use { stream ->
            stream.filter { it.fileName.toString().startsWith(PREFIX) && it.fileName.toString().endsWith(SUFFIX) }
                .toList()
                .mapNotNull { runCatching { ClassroomProtocol.json.decodeFromString(PendingEntry.serializer(), Files.readString(it)) }.getOrNull() }
        }
    }.getOrDefault(emptyList())

    fun clear(examId: String): Result<Unit> = runCatching { Files.deleteIfExists(fileOf(examId)) ; Unit }

    private fun fileOf(examId: String): Path {
        require(examId.all { it.isLetterOrDigit() || it == '-' }) { "id de prova inválido" }
        return dir.resolve("$PREFIX$examId$SUFFIX")
    }

    private companion object {
        const val PREFIX = "pending-"
        const val SUFFIX = ".json"
    }
}
