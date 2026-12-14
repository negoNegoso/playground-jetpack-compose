package dev.playground.classroom.teacher

import dev.playground.classroom.protocol.ClassroomProtocol
import kotlinx.serialization.Serializable
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

/** Um semestre da turma (ex.: "3º semestre"). Fica salvo no computador do professor. */
@Serializable
data class Semester(val id: String, val name: String)

/**
 * Cadastro de semestres do professor, guardado em um arquivo JSON.
 * Falha de disco ou arquivo corrompido nunca lança para fora: a lista volta vazia.
 */
class SemesterStore(private val file: Path) {
    private val lock = Any()

    fun all(): List<Semester> = synchronized(lock) { load() }

    fun add(name: String): Result<Semester> = synchronized(lock) {
        runCatching {
            val current = load()
            val semester = Semester(UUID.randomUUID().toString(), validName(name, current))
            save(current + semester)
            semester
        }
    }

    fun rename(id: String, name: String): Result<Unit> = synchronized(lock) {
        runCatching {
            val current = load()
            val clean = validName(name, current.filter { it.id != id })
            save(current.map { if (it.id == id) it.copy(name = clean) else it })
        }
    }

    fun remove(id: String): Result<Unit> = synchronized(lock) {
        runCatching { save(load().filter { it.id != id }) }
    }

    private fun validName(name: String, others: List<Semester>): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "O nome do semestre não pode ficar vazio." }
        require(clean.length <= MAX_NAME) { "O nome do semestre pode ter até $MAX_NAME caracteres." }
        require(others.none { it.name.equals(clean, ignoreCase = true) }) { "Já existe um semestre com esse nome." }
        return clean
    }

    private fun load(): List<Semester> = runCatching {
        if (!Files.exists(file)) emptyList()
        else ClassroomProtocol.json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Semester.serializer()), Files.readString(file))
    }.getOrDefault(emptyList())

    private fun save(semesters: List<Semester>) {
        Files.createDirectories(file.parent)
        Files.writeString(
            file,
            ClassroomProtocol.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Semester.serializer()), semesters),
        )
    }

    private companion object {
        const val MAX_NAME = 40
    }
}
