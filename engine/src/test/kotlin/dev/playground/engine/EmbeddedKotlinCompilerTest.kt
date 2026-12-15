package dev.playground.engine

import kotlinx.coroutines.runBlocking
import java.net.URLClassLoader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EmbeddedKotlinCompilerTest {

    private val compiler = EmbeddedKotlinCompiler()

    @Test
    fun `compila codigo kotlin simples e executa`() = runBlocking<Unit> {
        val result = compiler.compile(listOf(SourceFile("Hello.kt", "fun hello() = \"oi\"")))

        val success = assertIs<CompilationResult.Success>(result, result.diagnostics.joinToString("\n"))
        val loader = URLClassLoader(arrayOf(success.outputDir.toUri().toURL()), javaClass.classLoader)
        assertEquals("oi", loader.loadClass("HelloKt").getMethod("hello").invoke(null))
    }

    @Test
    fun `reporta erro com linha e coluna`() = runBlocking<Unit> {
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

    @Test
    fun `compila varios arquivos em pastas e aponta o caminho relativo no erro`() = runBlocking<Unit> {
        val sources = listOf(
            SourceFile("Main.kt", "fun main() = saudacao()"),
            SourceFile("util/Texto.kt", "fun saudacao(): String = 42"),
        )

        val failure = assertIs<CompilationResult.Failure>(compiler.compile(sources))

        assertEquals("util/Texto.kt", failure.diagnostics.first { it.severity == Severity.ERROR }.file)
    }

    @Test
    fun `recusa caminho fora da pasta de fontes`() {
        assertFailsWith<IllegalArgumentException> {
            runBlocking { compiler.compile(listOf(SourceFile("../fora.kt", "val x = 1"))) }
        }
    }

    @Test
    fun `serializable funciona com o plugin de serializacao`() = runBlocking<Unit> {
        val code = """
            import kotlinx.serialization.Serializable
            import kotlinx.serialization.json.Json

            @Serializable
            data class Rota(val id: Int)

            fun json(): String = Json.encodeToString(Rota.serializer(), Rota(7))
        """.trimIndent()

        val result = compiler.compile(listOf(SourceFile("Rota.kt", code)))

        val success = assertIs<CompilationResult.Success>(result, result.diagnostics.joinToString("\n"))
        val loader = URLClassLoader(arrayOf(success.outputDir.toUri().toURL()), javaClass.classLoader)
        assertEquals("{\"id\":7}", loader.loadClass("RotaKt").getMethod("json").invoke(null))
    }
}
