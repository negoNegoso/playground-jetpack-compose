package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.FolderNames
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.isDirectory
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * Grava as entregas no computador do professor: uma pasta por aplicação da prova e uma subpasta por aluno.
 * Mesmo aluno com entrega nova substitui a anterior; computadores com o mesmo nome ganham sufixo.
 */
@OptIn(ExperimentalPathApi::class)
class ExamDeliveryStore(private val root: Path) {
    fun save(examTitle: String, examId: String, student: String, computer: String, delivery: Delivery): Result<Path> = runCatching {
        val examDir = root.resolve("${safeName(examTitle)}-$examId").createDirectories()
        val existing = findStudentFolder(examDir, student)
        if (existing != null && readRecord(existing)?.code == delivery.code) return@runCatching existing

        val folder = existing ?: examDir.resolve(FolderNames.uniqueFolder(folderNames(examDir), safeName(computer)))
        if (existing != null) folder.deleteRecursively()
        folder.createDirectories()
        delivery.files.forEach { (name, content) ->
            val safe = AssignmentRules.safePath(name) ?: return@forEach
            val target = folder.resolve(safe)
            target.parent.createDirectories()
            target.writeText(content)
        }
        val record = DeliveryRecord(
            student = student,
            computer = computer,
            code = delivery.code,
            fileCount = delivery.files.size,
            droppedFiles = delivery.droppedFiles,
            submittedAtMillis = delivery.submittedAtMillis,
            receivedAtMillis = delivery.receivedAtMillis,
            lateByNetwork = delivery.lateByNetwork,
            files = delivery.files.keys.sorted(),
        )
        folder.resolve(RECORD_FILE).writeText(ClassroomProtocol.json.encodeToString(DeliveryRecord.serializer(), record))
        folder
    }

    private fun folderNames(dir: Path): Set<String> =
        Files.list(dir).use { stream -> stream.filter { it.isDirectory() }.map { it.name }.toList().toSet() }

    private fun findStudentFolder(dir: Path, student: String): Path? =
        Files.list(dir).use { stream ->
            stream.filter { it.isDirectory() }.toList().firstOrNull { readRecord(it)?.student == student }
        }

    private fun readRecord(folder: Path): DeliveryRecord? = runCatching {
        ClassroomProtocol.json.decodeFromString(DeliveryRecord.serializer(), folder.resolve(RECORD_FILE).readText())
    }.getOrNull()

    private fun safeName(title: String): String =
        title.map { if (it.isLetterOrDigit() || it == ' ' || it == '-') it else '_' }
            .joinToString("").trim().replace(' ', '-').take(40).ifBlank { "prova" }

    companion object {
        const val RECORD_FILE = "entrega.json"
    }
}

/** O que fica gravado junto da entrega, para o professor conferir o comprovante. */
@Serializable
data class DeliveryRecord(
    val student: String,
    val computer: String,
    val code: String,
    val fileCount: Int,
    val droppedFiles: Int,
    val submittedAtMillis: Long,
    val receivedAtMillis: Long,
    val lateByNetwork: Boolean,
    val files: List<String>,
)
