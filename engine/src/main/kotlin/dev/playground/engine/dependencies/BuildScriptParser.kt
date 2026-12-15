package dev.playground.engine.dependencies

/** Uma linha `implementation("grupo:artefato[:versão]")` do `build.gradle.kts`, com a [line] (1 = primeira). */
data class DependencyDeclaration(val coordinates: String, val version: String?, val line: Int)

/** O que o playground entendeu do `build.gradle.kts`: as declarações e as linhas do bloco que não entendeu. */
data class ParsedBuildScript(val declarations: List<DependencyDeclaration>, val ignoredLines: List<Int>)

/**
 * Lê o bloco `dependencies { }` de um `build.gradle.kts`, como no Android. Só
 * `implementation("grupo:artefato[:versão]")` vale; o resto do arquivo (plugins, comentários) é ignorado.
 * Não executa nada: é só leitura de texto.
 */
object BuildScriptParser {
    /** Nome do arquivo, na raiz do projeto. */
    const val FILE_NAME = "build.gradle.kts"

    private const val BLOCK = "dependencies"
    private val IMPLEMENTATION = Regex("""^implementation\s*\(\s*"([^"]*)"\s*\)$""")

    /** Lê [text]; nunca lança exceção (texto estranho vira linha ignorada ou nada). */
    fun parse(text: String): ParsedBuildScript {
        val statements = blockStatements(stripComments(text))
        val declarations = mutableListOf<DependencyDeclaration>()
        val ignored = mutableListOf<Int>()
        statements.forEach { (line, statement) ->
            val declaration = IMPLEMENTATION.matchEntire(statement)?.groupValues?.get(1)?.let { toDeclaration(it, line) }
            if (declaration != null) declarations += declaration else ignored += line
        }
        return ParsedBuildScript(declarations, ignored.distinct())
    }

    private fun toDeclaration(raw: String, line: Int): DependencyDeclaration? {
        val parts = raw.trim().split(':').map(String::trim)
        if (parts.size !in 2..3 || parts.any(String::isEmpty)) return null
        return DependencyDeclaration("${parts[0]}:${parts[1]}", parts.getOrNull(2), line)
    }

    /** Troca comentários por espaços, mantendo as quebras de linha (os números de linha não mudam). */
    private fun stripComments(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        var inString = false
        while (i < text.length) {
            val c = text[i]
            val next = text.getOrNull(i + 1)
            when {
                inString -> {
                    out.append(c)
                    if (c == '"' || c == '\n') inString = false
                    i++
                }
                c == '"' -> { inString = true; out.append(c); i++ }
                c == '/' && next == '/' -> while (i < text.length && text[i] != '\n') { out.append(' '); i++ }
                c == '/' && next == '*' -> {
                    val end = text.indexOf("*/", i + 2).let { if (it < 0) text.length else it + 2 }
                    while (i < end) { out.append(if (text[i] == '\n') '\n' else ' '); i++ }
                }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }

    /** Trechos de cada linha dentro de `dependencies { }`, com o número da linha. Blocos aninhados viram texto do trecho. */
    private fun blockStatements(text: String): List<Pair<Int, String>> {
        val result = mutableListOf<Pair<Int, String>>()
        var line = 1
        var depth = 0
        var insideBlock = false
        var blockDepth = 0
        val current = StringBuilder()
        fun flush() {
            val statement = current.toString().trim()
            if (insideBlock && statement.isNotEmpty()) {
                statement.split(';').map(String::trim).filter(String::isNotEmpty).forEach { result += line to it }
            }
            current.clear()
        }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '\n' -> { flush(); line++ }
                c == '{' -> {
                    if (!insideBlock && depth == 0 && precededByBlockName(text, i)) {
                        insideBlock = true
                        blockDepth = depth + 1
                        current.clear()
                    } else if (insideBlock) {
                        current.append(c)
                    }
                    depth++
                }
                c == '}' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    if (insideBlock && depth < blockDepth) { flush(); insideBlock = false } else if (insideBlock) current.append(c)
                }
                insideBlock -> current.append(c)
            }
            i++
        }
        flush()
        return result
    }

    /** Se o `{` em [braceIndex] abre `dependencies`: olha para trás sem copiar o texto (arquivo grande não trava). */
    private fun precededByBlockName(text: String, braceIndex: Int): Boolean {
        var end = braceIndex
        while (end > 0 && text[end - 1].isWhitespace()) end--
        val start = end - BLOCK.length
        if (start < 0 || !text.regionMatches(start, BLOCK, 0, BLOCK.length)) return false
        val previous = text.getOrNull(start - 1) ?: return true
        return !previous.isLetterOrDigit() && previous != '_' && previous != '.'
    }
}
