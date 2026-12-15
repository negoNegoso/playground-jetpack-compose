package dev.playground.engine.dependencies

/**
 * Edita o `build.gradle.kts` para a tela Bibliotecas: acrescenta ou tira uma linha `implementation(...)`
 * sem mexer no resto do arquivo (comentários e formatação do aluno ficam).
 */
object BuildScriptEditor {
    private const val INDENT = "    "
    private const val HEADER = "// Bibliotecas do projeto. O playground lê só o bloco dependencies, como num projeto Android."

    /** [text] com [library] declarada; cria o arquivo mínimo se [text] for null ou vazio. */
    fun add(text: String?, library: Library): String {
        if (text.isNullOrBlank()) return "$HEADER\ndependencies {\n$INDENT${library.declaration}\n}\n"
        if (BuildScriptParser.parse(text).declarations.any { library.matches(it.coordinates) }) return text
        val block = BuildScriptParser.dependenciesBlock(text)
            ?: return text.trimEnd() + "\n\ndependencies {\n$INDENT${library.declaration}\n}\n"
        val close = block.last
        return text.substring(0, close).trimEnd() + "\n$INDENT${library.declaration}\n" + text.substring(close)
    }

    /** [text] sem nenhuma declaração de [library] (pela coordenada principal ou por um alias). */
    fun remove(text: String, library: Library): String {
        val lines = BuildScriptParser.parse(text).declarations
            .filter { library.matches(it.coordinates) }
            .map { it.line }
            .toSet()
        if (lines.isEmpty()) return text
        val coordinates = (listOf(library.coordinates) + library.aliases).joinToString("|") { Regex.escape(it) }
        val declaration = Regex("""implementation\s*\(\s*"\s*(?:$coordinates)(?::[^"]*)?\s*"\s*\)\s*;?""")
        return text.split('\n').mapIndexedNotNull { index, line ->
            if (index + 1 !in lines) return@mapIndexedNotNull line
            val rest = declaration.replace(line, "")
            if (rest.isBlank()) null else rest.replace(Regex("""\{\s+}"""), "{ }")
        }.joinToString("\n")
    }
}
