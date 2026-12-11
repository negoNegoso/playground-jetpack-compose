package dev.playground.engine

import kotlinx.coroutines.runBlocking
import java.net.URLClassLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EmbeddedKotlinCompilerTest {

    private val compiler = EmbeddedKotlinCompiler()

    @Test
    fun `compila codigo kotlin simples e executa`() = runBlocking {
        val result = compiler.compile(listOf(SourceFile("Hello.kt", "fun hello() = \"oi\"")))

        val success = assertIs<CompilationResult.Success>(result, result.diagnostics.joinToString("\n"))
        val loader = URLClassLoader(arrayOf(success.outputDir.toUri().toURL()), javaClass.classLoader)
        assertEquals("oi", loader.loadClass("HelloKt").getMethod("hello").invoke(null))
    }

    @Test
    fun `reporta erro com linha e coluna`() = runBlocking {
        val code = """
            fun broken(): Int {
                return "texto"
            }
        """.trimIndent()

        val result = compiler.compile(listOf(SourceFile("Broken.kt", code)))

        val failure = assertIs<CompilationResult.Failure>(result)
        val error = failure.diagnostics.first { it.severity == Severity.ERROR }
        assertEquals("Broken.kt", error.file)
        assertEquals(2, error.line)
        assertTrue(error.column!! > 0)
    }
}
