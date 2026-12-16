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
        val statements = blockStatements(lex(text))
        val declarations = mutableListOf<DependencyDeclaration>()
        val ignored = mutableListOf<Int>()
        statements.forEach { (line, statement) ->
            val declaration = IMPLEMENTATION.matchEntire(statement)?.groupValues?.get(1)?.let { toDeclaration(it, line) }
            if (declaration != null) declarations += declaration else ignored += line
        }
        return ParsedBuildScript(declarations, ignored.distinct())
    }

    /**
     * Posição do bloco `dependencies { }` de nível mais alto: do `{` ao `}` que o fecha (ou ao fim do
     * texto, se não fechar). Null se não houver bloco.
     */
    fun dependenciesBlock(text: String): IntRange? {
        val lexed = lex(text)
        var depth = 0
        var open = -1
        for (i in text.indices) {
            if (!lexed.code[i]) continue
            when (lexed.text[i]) {
                '{' -> {
                    if (open < 0 && depth == 0 && precededByBlockName(lexed.text, i)) open = i
                    depth++
                }
                '}' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    if (open >= 0 && depth == 0) return open..i
                }
            }
        }
        return if (open >= 0) open..text.length else null
    }

    private fun toDeclaration(raw: String, line: Int): DependencyDeclaration? {
        val parts = raw.trim().split(':').map(String::trim)
        if (parts.size !in 2..3 || parts.any(String::isEmpty)) return null
        return DependencyDeclaration("${parts[0]}:${parts[1]}", parts.getOrNull(2), line)
    }

    /**
     * Uma passada pelo texto: comentários viram espaço (as quebras de linha ficam, então os números de
     * linha não mudam) e [code] marca o que é código, fora de textos entre aspas. Assim chaves e `//`
     * dentro de textos (`"https://..."`, `"{"`) não confundem a leitura.
     */
    private class Lexed(val text: String, val code: BooleanArray)

    private fun lex(source: String): Lexed {
        val out = StringBuilder(source.length)
        val code = BooleanArray(source.length)
        var i = 0
        fun emit(c: Char, isCode: Boolean) {
            code[out.length] = isCode
            out.append(c)
        }
        while (i < source.length) {
            val c = source[i]
            when {
                source.startsWith("\"\"\"", i) -> {
                    val end = source.indexOf("\"\"\"", i + 3).let { if (it < 0) source.length else it + 3 }
                    while (i < end) emit(source[i++], false)
                }
                c == '"' -> {
                    emit(source[i++], true)
                    while (i < source.length && source[i] != '"' && source[i] != '\n') {
                        if (source[i] == '\\' && i + 1 < source.length && source[i + 1] != '\n') emit(source[i++], false)
                        emit(source[i++], false)
                    }
                    if (i < source.length && source[i] == '"') emit(source[i++], true)
                }
                source.startsWith("//", i) -> while (i < source.length && source[i] != '\n') { emit(' ', true); i++ }
                source.startsWith("/*", i) -> {
                    val end = source.indexOf("*/", i + 2).let { if (it < 0) source.length else it + 2 }
                    while (i < end) { emit(if (source[i] == '\n') '\n' else ' ', true); i++ }
                }
                else -> emit(source[i++], true)
            }
        }
        return Lexed(out.toString(), code)
    }

    /** Trechos de cada linha dentro de `dependencies { }`, com o número da linha. Blocos aninhados viram texto do trecho. */
    private fun blockStatements(lexed: Lexed): List<Pair<Int, String>> {
        val text = lexed.text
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
        for (i in text.indices) {
            val c = text[i]
            val isCode = lexed.code[i]
            when {
                c == '\n' -> {
                    flush()
                    line++
                }
                isCode && c == '{' -> {
                    if (!insideBlock && depth == 0 && precededByBlockName(text, i)) {
                        insideBlock = true
                        blockDepth = depth + 1
                        current.clear()
                    } else if (insideBlock) {
                        current.append(c)
                    }
                    depth++
                }
                isCode && c == '}' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    if (insideBlock && depth < blockDepth) {
                        flush()
                        insideBlock = false
                    } else if (insideBlock) {
                        current.append(c)
                    }
                }
                insideBlock -> current.append(c)
            }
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
