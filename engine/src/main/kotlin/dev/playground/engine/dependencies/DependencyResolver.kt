package dev.playground.engine.dependencies

import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity
import dev.playground.engine.SourceFile

/** Bibliotecas que o projeto vai usar e os problemas encontrados no `build.gradle.kts`. */
data class Resolution(val libraries: Set<Library>, val diagnostics: List<Diagnostic>) {
    /** Se algum problema impede compilar (biblioteca que não existe offline). */
    val hasErrors: Boolean get() = diagnostics.any { it.severity == Severity.ERROR }
}

/** Confere o `build.gradle.kts` do projeto contra o [catalog] embutido e explica, em português, o que não dá. */
class DependencyResolver(
    private val catalog: List<Library> = LibraryCatalog.all,
    private val androidOnly: Set<String> = LibraryCatalog.androidOnly,
) {

    private val defaults = catalog.filter { it.includedByDefault }.toSet()
    private val optionals = catalog.filterNot { it.includedByDefault }

    /** Resolve [buildScript] (null = projeto sem `build.gradle.kts`, só as incluídas por padrão). */
    fun resolve(buildScript: String?): Resolution {
        if (buildScript == null) return Resolution(defaults, emptyList())
        val parsed = BuildScriptParser.parse(buildScript)
        val diagnostics = mutableListOf<Diagnostic>()
        val chosen = defaults.toMutableSet()
        parsed.ignoredLines.forEach { line ->
            diagnostics += warning(line, "Linha ignorada: o playground só lê implementation(\"grupo:artefato:versão\") dentro de dependencies { }.")
        }
        parsed.declarations.forEach { declaration ->
            val library = catalog.firstOrNull { it.matches(declaration.coordinates) }
            when {
                library == null && declaration.coordinates in androidOnly -> diagnostics += warning(
                    declaration.line,
                    "${declaration.coordinates} só existe no Android; o playground não precisa dela (linha ignorada).",
                )
                library == null -> diagnostics += error(declaration.line, unavailableMessage(declaration.coordinates))
                // Só compara versão na coordenada principal: as do Android têm numeração própria.
                declaration.version != null && declaration.coordinates == library.coordinates && declaration.version != library.version -> {
                    chosen += library
                    diagnostics += warning(
                        declaration.line,
                        "Versão ${declaration.version} pedida; será usada a ${library.version}, que vem com o playground.",
                    )
                }
                else -> chosen += library
            }
        }
        return Resolution(chosen, diagnostics.sortedBy { it.line })
    }

    /** Dica na linha de cada `import` de uma biblioteca opcional que não está em [selected]. */
    fun importHints(sources: List<SourceFile>, selected: Set<Library>): List<Diagnostic> {
        val missing = optionals.filterNot { it in selected }
        if (missing.isEmpty()) return emptyList()
        return sources.flatMap { source ->
            source.content.lineSequence().mapIndexedNotNull { index, text ->
                val imported = IMPORT.matchEntire(text.trim())?.groupValues?.get(1) ?: return@mapIndexedNotNull null
                val library = missing.firstOrNull { lib -> lib.packages.any { imported == it || imported.startsWith("$it.") } }
                    ?: return@mapIndexedNotNull null
                Diagnostic(
                    severity = Severity.WARNING,
                    message = "${library.name} não está declarada. Adicione ${library.declaration} " +
                        "no ${BuildScriptParser.FILE_NAME} (ou use a tela Bibliotecas).",
                    file = source.name,
                    line = index + 1,
                )
            }.toList()
        }
    }

    private fun unavailableMessage(coordinates: String): String =
        "A biblioteca $coordinates não está disponível offline. Disponíveis para declarar: " +
            optionals.joinToString { it.coordinates } + " (veja a tela Bibliotecas)."

    private fun error(line: Int, message: String) = Diagnostic(Severity.ERROR, message, BuildScriptParser.FILE_NAME, line)

    private fun warning(line: Int, message: String) = Diagnostic(Severity.WARNING, message, BuildScriptParser.FILE_NAME, line)

    private companion object {
        val IMPORT = Regex("""^import\s+([\w.]+)(?:\.\*)?(?:\s+as\s+\w+)?;?$""")
    }
}
