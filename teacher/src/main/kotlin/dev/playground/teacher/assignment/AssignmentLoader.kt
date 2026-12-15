package dev.playground.teacher.assignment

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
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

    /** Monta o enunciado de [path] (arquivo ou pasta). Lança [IOException] com a mensagem para o professor (arquivo que não é de texto, inexistente ou acima dos limites). */
    fun load(path: Path): Assignment {
        val candidates: Sequence<Pair<String, Path>> = when {
            path.isRegularFile() -> {
                if (!AssignmentRules.isTextFile(path.name)) throw IOException("Só dá para enviar arquivos .kt ou de texto")
                sequenceOf(path.name to path)
            }
            path.isDirectory() -> return build(path.name, filesIn(path))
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
            val size = runCatching { file.fileSize() }.getOrNull() ?: continue // apagado ou sem permissão: pula
            if (files.size >= AssignmentRules.MAX_FILES || size > AssignmentRules.MAX_TOTAL_CHARS) throw IOException(TOO_BIG)
            val content = runCatching { file.readText() }.getOrNull() ?: continue // sem permissão: pula
            total += content.length
            if (total > AssignmentRules.MAX_TOTAL_CHARS) throw IOException(TOO_BIG)
            files[safe] = content
        }
        if (files.isEmpty()) throw IOException("Nenhum arquivo .kt (ou de texto) pôde ser lido para enviar")
        // O aluno aplica as mesmas regras: o que sair aqui é exatamente o que ele vai receber.
        return AssignmentRules.sanitize(Assignment(title, files))
    }

    /**
     * Arquivos da pasta, sem entrar em pastas ocultas (.git, .gradle) e pulando
     * o que não dá para ler, em vez de desistir do enunciado inteiro.
     */
    private fun filesIn(root: Path): Sequence<Pair<String, Path>> {
        val found = mutableListOf<Path>()
        var stoppedEarly = false
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult =
                if (dir != root && isHidden(dir)) FileVisitResult.SKIP_SUBTREE else FileVisitResult.CONTINUE

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile && AssignmentRules.isTextFile(file.name) && !isHidden(file)) found.add(file)
                // Mais que o limite já basta para recusar: não precisa varrer o resto (ex.: pasta pessoal inteira).
                stoppedEarly = found.size > AssignmentRules.MAX_FILES * 4
                return if (stoppedEarly) FileVisitResult.TERMINATE else FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: java.io.IOException): FileVisitResult = FileVisitResult.CONTINUE
        })
        if (stoppedEarly) throw IOException(TOO_BIG)
        return found.sorted().asSequence().map { it.relativeTo(root).joinToString("/") to it }
    }

    private fun isHidden(path: Path): Boolean =
        path.name.startsWith(".") || runCatching { path.isHidden() }.getOrDefault(false)
}
