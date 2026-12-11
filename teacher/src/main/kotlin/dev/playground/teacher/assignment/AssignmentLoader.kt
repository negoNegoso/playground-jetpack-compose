package dev.playground.teacher.assignment

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.isDirectory
import kotlin.io.path.isHidden
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText
import kotlin.io.path.relativeTo

/** Lê um arquivo ou uma pasta do professor e monta o enunciado (só arquivos de texto). */
object AssignmentLoader {
    private val TEXT_EXTENSIONS = setOf("kt", "kts", "txt", "md", "json", "xml", "csv")

    fun load(path: Path): Assignment {
        val files: Map<String, String> = when {
            path.isRegularFile() -> mapOf(path.name to path.readText())
            path.isDirectory() -> Files.walk(path).use { stream ->
                stream.filter { it.isRegularFile() && it.extension.lowercase() in TEXT_EXTENSIONS && !isHidden(it, path) }
                    .sorted()
                    .toList()
                    .associate { it.relativeTo(path).joinToString("/") to it.readText() }
            }
            else -> throw IOException("Arquivo não encontrado: $path")
        }
        if (files.isEmpty()) throw IOException("A pasta não tem arquivos .kt (nem de texto) para enviar")
        val title = if (path.isDirectory()) path.name else path.nameWithoutExtension
        val total = files.values.sumOf { it.length }
        if (files.size > AssignmentRules.MAX_FILES || total > AssignmentRules.MAX_TOTAL_CHARS) {
            throw IOException("Enunciado grande demais (máximo ${AssignmentRules.MAX_FILES} arquivos e 500 mil caracteres)")
        }
        return Assignment(title, files)
    }

    private fun isHidden(file: Path, root: Path): Boolean =
        file.relativeTo(root).any { it.name.startsWith(".") } || runCatching { file.isHidden() }.getOrDefault(false)
}
