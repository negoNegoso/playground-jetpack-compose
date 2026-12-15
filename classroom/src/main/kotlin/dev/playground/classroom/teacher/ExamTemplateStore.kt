package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import kotlinx.serialization.Serializable
import java.nio.file.Path
import java.util.UUID

/**
 * Prova cadastrada (regra P1): título, enunciado e tipo de horário. Aplicar cria uma prova nova em
 * [ExamRegistry]; editar aqui não mexe em aplicações que já estão rodando (regra P3).
 */
@Serializable
data class ExamTemplate(
    val id: String,
    val title: String,
    val files: Map<String, String>,
    /** Nulo: prova sem horário. */
    val durationMinutes: Int?,
)

/** Provas cadastradas do professor, guardadas em um arquivo JSON. Falha de disco nunca lança para fora. */
class ExamTemplateStore(file: Path) {
    private val lock = Any()
    private val storage = JsonListFile(file, ExamTemplate.serializer())

    fun all(): List<ExamTemplate> = synchronized(lock) { load() }

    fun add(title: String, files: Map<String, String>, durationMinutes: Int?): Result<ExamTemplate> = synchronized(lock) {
        runCatching {
            val template = ExamTemplate(UUID.randomUUID().toString(), cleanTitle(title), sanitize(title, files), durationMinutes)
            save(load() + template)
            template
        }
    }

    fun update(id: String, title: String, files: Map<String, String>, durationMinutes: Int?): Result<Unit> = synchronized(lock) {
        runCatching {
            save(
                load().map {
                    if (it.id == id) it.copy(title = cleanTitle(title), files = sanitize(title, files), durationMinutes = durationMinutes) else it
                },
            )
        }
    }

    fun duplicate(id: String): Result<ExamTemplate> = synchronized(lock) {
        runCatching {
            val current = load()
            val original = current.firstOrNull { it.id == id } ?: error("Prova cadastrada não encontrada.")
            val copy = original.copy(id = UUID.randomUUID().toString(), title = "${original.title} (cópia)")
            save(current + copy)
            copy
        }
    }

    fun remove(id: String): Result<Unit> = synchronized(lock) { runCatching { save(load().filter { it.id != id }) } }

    private fun cleanTitle(title: String): String {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "O título da prova não pode ficar vazio." }
        return clean
    }

    private fun sanitize(title: String, files: Map<String, String>): Map<String, String> =
        AssignmentRules.sanitize(Assignment(title, files)).files

    private fun load(): List<ExamTemplate> = storage.read()

    private fun save(templates: List<ExamTemplate>) = storage.write(templates)
}
