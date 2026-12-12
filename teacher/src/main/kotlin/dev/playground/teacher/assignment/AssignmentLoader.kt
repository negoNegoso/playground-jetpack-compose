package dev.playground.teacher.assignment

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.fileSize
import kotlin.io.path.isDirectory
import kotlin.io.path.isHidden
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension
import kotlin.io.path.readText
import kotlin.io.path.relativeTo

/**
 * Lê um arquivo ou uma pasta do professor e monta o enunciado. Só entra o que o
 * aluno vai aceitar ([AssignmentRules]), e a leitura para assim que passar dos
 * limites: escolher sem querer uma pasta enorme não trava o app.
 */
object AssignmentLoader {
    private val TOO_BIG = "Enunciado grande demais (máximo ${AssignmentRules.MAX_FILES} arquivos e 500 mil caracteres)"

    fun load(path: Path): Assignment {
        val candidates: Sequence<Pair<String, Path>> = when {
            path.isRegularFile() -> {
                if (!AssignmentRules.isTextFile(path.name)) throw IOException("Só dá para enviar arquivos .kt ou de texto")
                sequenceOf(path.name to path)
            }
            path.isDirectory() -> return Files.walk(path).use { stream ->
                build(path.name, stream.iterator().asSequence().filter { it.isRegularFile() && !isHidden(it, path) }
                    .map { it.relativeTo(path).joinToString("/") to it })
            }
            else -> throw IOException("Arquivo não encontrado: $path")
        }
        return build(path.nameWithoutExtension, candidates)
    }

    private fun build(title: String, candidates: Sequence<Pair<String, Path>>): Assignment {
        var total = 0L
        val files = linkedMapOf<String, String>()
        for ((relative, file) in candidates) {
            val safe = AssignmentRules.safePath(relative) ?: continue
            // Em UTF-8 cada caractere ocupa pelo menos 1 byte: o tamanho do arquivo já basta para recusar.
            if (files.size >= AssignmentRules.MAX_FILES || file.fileSize() > AssignmentRules.MAX_TOTAL_CHARS) throw IOException(TOO_BIG)
            val content = file.readText()
            total += content.length
            if (total > AssignmentRules.MAX_TOTAL_CHARS) throw IOException(TOO_BIG)
            files[safe] = content
        }
        if (files.isEmpty()) throw IOException("A pasta não tem arquivos .kt (nem de texto) para enviar")
        // O aluno aplica as mesmas regras: o que sair aqui é exatamente o que ele vai receber.
        return AssignmentRules.sanitize(Assignment(title, files.toSortedMap()))
    }

    private fun isHidden(file: Path, root: Path): Boolean =
        file.relativeTo(root).any { it.name.startsWith(".") } || runCatching { file.isHidden() }.getOrDefault(false)
}
