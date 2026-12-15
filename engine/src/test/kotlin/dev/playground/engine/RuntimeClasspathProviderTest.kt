package dev.playground.engine

import dev.playground.engine.dependencies.LibraryCatalog
import java.io.File
import java.nio.file.Files
import kotlin.io.path.createFile
import kotlin.io.path.name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RuntimeClasspathProviderTest {

    private val dir = Files.createTempDirectory("classpath")
    private val jars = listOf(
        "runtime-desktop-1.13.0.jar",
        "material-icons-extended-desktop-1.7.3.jar",
        "material-icons-core-desktop-1.7.3.jar",
        "kotlin-compiler-embeddable-2.5.0.jar",
        "kotlin-compose-compiler-plugin-embeddable-2.5.0.jar",
        "kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar",
    ).map { dir.resolve(it).createFile() }
    private val provider = RuntimeClasspathProvider(jars.joinToString(File.pathSeparator))

    @Test
    fun `sem declarar, os icones ficam fora do classpath do aluno`() {
        assertEquals(listOf("runtime-desktop-1.13.0.jar"), provider.compileClasspath().map { it.name })
    }

    @Test
    fun `icones declarados entram no classpath do aluno`() {
        val names = provider.compileClasspath(setOf(LibraryCatalog.materialIconsExtended)).map { it.name }

        assertTrue("material-icons-extended-desktop-1.7.3.jar" in names)
        assertTrue("material-icons-core-desktop-1.7.3.jar" in names)
        assertTrue(names.none { it.startsWith("kotlin-") })
    }

    @Test
    fun `aplica os plugins do Compose e da serializacao`() {
        assertEquals(
            listOf("kotlin-compose-compiler-plugin-embeddable-2.5.0.jar", "kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar"),
            provider.compilerPlugins().map { it.name },
        )
    }
}
