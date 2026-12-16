package dev.playground.engine.dependencies

/**
 * Edita o `build.gradle.kts` para a tela Bibliotecas: acrescenta ou tira uma linha `implementation(...)`
 * sem mexer no resto do arquivo (comentários e formatação do aluno ficam).
 */
object BuildScriptEditor {
    private const val INDENT = "    "
    private const val HEADER = "// Bibliotecas do projeto. O playground lê só o bloco dependencies, como num projeto Android."

    /**
     * [text] com [library] declarada; cria o arquivo mínimo se [text] for null ou vazio. Null se não der
     * para declarar sem mexer no que o aluno escreveu (ex.: comentário de bloco ou texto de três aspas aberto no fim),
     * para quem chama avisar em vez de gravar uma linha que o playground não leria.
     */
    fun add(text: String?, library: Library): String? {
        if (text.isNullOrBlank()) return "$HEADER\ndependencies {\n$INDENT${library.declaration}\n}\n"
        if (declares(text, library)) return text
        val block = BuildScriptParser.dependenciesBlock(text)
        val updated = if (block == null) {
            text.trimEnd() + "\n\ndependencies {\n$INDENT${library.declaration}\n}\n"
        } else {
            val close = block.last
            text.substring(0, close).trimEnd() + "\n$INDENT${library.declaration}\n" + text.substring(close)
        }
        return updated.takeIf { declares(it, library) }
    }

    /**
     * [text] sem nenhuma declaração de [library] (pela coordenada principal ou por um alias). Null se
     * alguma declaração ficou num formato que o editor não sabe tirar sozinho.
     */
    fun remove(text: String, library: Library): String? {
        val lines = BuildScriptParser.parse(text).declarations
            .filter { library.matches(it.coordinates) }
            .map { it.line }
            .toSet()
        if (lines.isEmpty()) return text
        // Mesmo formato que o parser aceita: espaços livres em volta de cada `:`.
        val coordinates = (listOf(library.coordinates) + library.aliases).joinToString("|") { coords ->
            coords.split(':').joinToString("""\s*:\s*""") { Regex.escape(it) }
        }
        val declaration = Regex("""implementation\s*\(\s*"\s*(?:$coordinates)(?:\s*:[^"]*)?\s*"\s*\)\s*;?""")
        val updated = text.split('\n').mapIndexedNotNull { index, line ->
            if (index + 1 !in lines) return@mapIndexedNotNull line
            val rest = declaration.replace(line, "")
            if (rest.isBlank()) null else rest.replace(Regex("""\{\s+}"""), "{ }")
        }.joinToString("\n")
        return updated.takeUnless { declares(it, library) }
    }

    private fun declares(text: String, library: Library) =
        BuildScriptParser.parse(text).declarations.any { library.matches(it.coordinates) }
}
