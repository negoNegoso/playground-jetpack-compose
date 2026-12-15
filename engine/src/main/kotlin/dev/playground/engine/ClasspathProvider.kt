package dev.playground.engine

import java.io.File
import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.name

/** Fornece ao compilador embutido o classpath do código do aluno e o plugin do Compose. */
interface ClasspathProvider {
    /** Jars contra os quais o código do aluno compila (Compose, Material 3, Navigation...). */
    fun compileClasspath(): List<Path>

    /** Jar do plugin do compilador Compose, aplicado a toda compilação. */
    fun composeCompilerPlugin(): Path
}

/**
 * Reaproveita o classpath do próprio app em execução. Assim o código do aluno
 * compila contra exatamente as mesmas versões de Compose que o app usa para
 * renderizar, tanto em desenvolvimento quanto no instalador (offline).
 */
class RuntimeClasspathProvider(
    private val rawClasspath: String = System.getProperty("java.class.path"),
) : ClasspathProvider {

    private val entries: List<Path> by lazy {
        rawClasspath.split(File.pathSeparator)
            .filter { it.isNotBlank() }
            .map { Path(it) }
            .filter { it.exists() }
    }

    override fun compileClasspath(): List<Path> =
        entries.filterNot { entry -> EXCLUDED_PREFIXES.any { entry.name.startsWith(it) } }

    override fun composeCompilerPlugin(): Path =
        entries.firstOrNull { it.name.startsWith(COMPOSE_PLUGIN_PREFIX) }
            ?: error("Plugin do compilador Compose não encontrado no classpath")

    private companion object {
        const val COMPOSE_PLUGIN_PREFIX = "kotlin-compose-compiler-plugin-embeddable"

        /** Jars do próprio compilador: desnecessários para o código do aluno. */
        val EXCLUDED_PREFIXES = listOf(
            "kotlin-compiler-embeddable",
            COMPOSE_PLUGIN_PREFIX,
            "kotlin-daemon-embeddable",
            "kotlin-scripting-",
            "trove4j",
            "intellij-",
        )
    }
}
