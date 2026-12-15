package dev.playground.engine

import dev.playground.engine.dependencies.Library
import dev.playground.engine.dependencies.LibraryCatalog
import java.io.File
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.name

/** Fornece ao compilador embutido o classpath do código do aluno e os plugins do compilador. */
interface ClasspathProvider {
    /**
     * Jars contra os quais o código do aluno compila (Compose, Material 3, Navigation...). Bibliotecas
     * opcionais do catálogo só entram se estiverem em [libraries].
     */
    fun compileClasspath(libraries: Set<Library> = emptySet()): List<Path>

    /** Jars dos plugins do compilador aplicados a toda compilação (Compose e Serialization). */
    fun compilerPlugins(): List<Path>
}

/**
 * Reaproveita o classpath do próprio app em execução. Assim o código do aluno
 * compila contra exatamente as mesmas versões de Compose que o app usa para
 * renderizar, tanto em desenvolvimento quanto no instalador (offline).
 */
class RuntimeClasspathProvider(
    private val rawClasspath: String = System.getProperty("java.class.path"),
    private val catalog: List<Library> = LibraryCatalog.all,
) : ClasspathProvider {

    private val entries: List<Path> by lazy {
        rawClasspath.split(File.pathSeparator)
            .filter { it.isNotBlank() }
            .map { Path(it) }
            .filter { it.exists() }
    }

    override fun compileClasspath(libraries: Set<Library>): List<Path> {
        val excluded = EXCLUDED_PREFIXES + catalog
            .filter { !it.includedByDefault && it !in libraries }
            .flatMap { it.jarPrefixes }
        return entries.filterNot { entry -> excluded.any { entry.name.startsWith(it) } }
    }

    override fun compilerPlugins(): List<Path> = PLUGIN_PREFIXES.map { prefix ->
        entries.firstOrNull { it.name.startsWith(prefix) }
            ?: error("Plugin do compilador não encontrado no classpath: $prefix")
    }

    private companion object {
        val PLUGIN_PREFIXES = listOf(
            "kotlin-compose-compiler-plugin-embeddable",
            "kotlin-serialization-compiler-plugin-embeddable",
        )

        /** Jars do próprio compilador e dos plugins: desnecessários para o código do aluno. */
        val EXCLUDED_PREFIXES = PLUGIN_PREFIXES + listOf(
            "kotlin-compiler-embeddable",
            "kotlin-daemon-embeddable",
            "kotlin-scripting-",
            "trove4j",
            "intellij-",
        )
    }
}
