package dev.playground.app.presentation

import dev.playground.engine.CompilationResult
import dev.playground.engine.Severity
import dev.playground.engine.SourceCompiler
import dev.playground.engine.dependencies.Library
import dev.playground.engine.dependencies.LibraryCatalog
import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PreviewPipelineTest {

    private val received = mutableListOf<Set<Library>>()
    private val compiler = SourceCompiler { _, libraries ->
        received += libraries
        CompilationResult.Success(Path.of("."), emptyList(), 5)
    }
    private val pipeline = PreviewPipeline(compiler, { Result.success({}) })
    private val icons = LibraryCatalog.materialIconsExtended

    @Test
    fun `erro no build gradle kts nao compila e aponta o arquivo do projeto`() = runBlocking<Unit> {
        val request = CompileRequest.of(
            "aula3",
            mapOf("Main.kt" to "fun App() {}", "build.gradle.kts" to "dependencies {\n implementation(\"io.coil-kt:coil-compose:2.7.0\")\n}"),
        )

        val state = pipeline.run(request)

        assertTrue(received.isEmpty())
        assertEquals(PreviewState.CompileError(1), state.preview)
        val item = state.diagnostics.single()
        assertEquals("aula3/build.gradle.kts", item.workspacePath)
        assertEquals(2, item.diagnostic.line)
    }

    @Test
    fun `bibliotecas declaradas chegam ao compilador`() = runBlocking<Unit> {
        val request = CompileRequest.of(
            null,
            mapOf("Main.kt" to "fun App() {}", "build.gradle.kts" to "dependencies { implementation(\"${icons.coordinates}:${icons.version}\") }"),
        )

        val state = pipeline.run(request)

        assertIs<PreviewState.Ready>(state.preview)
        assertTrue(icons in received.single())
    }

    @Test
    fun `sem build gradle kts compila so com as incluidas`() = runBlocking<Unit> {
        pipeline.run(CompileRequest.of("p", mapOf("Main.kt" to "fun App() {}")))

        assertTrue(icons !in received.single())
    }

    @Test
    fun `import de opcional nao declarada vira dica no arquivo`() = runBlocking<Unit> {
        val state = pipeline.run(
            CompileRequest.of("p", mapOf("telas/Inicio.kt" to "import androidx.compose.material.icons.Icons\nfun App() {}")),
        )

        val hint = state.diagnostics.single()
        assertEquals(Severity.WARNING, hint.diagnostic.severity)
        assertEquals("p/telas/Inicio.kt", hint.workspacePath)
    }

    @Test
    fun `of separa os fontes kt do build gradle kts e ignora outros arquivos`() {
        val request = CompileRequest.of("p", mapOf("Main.kt" to "a", "build.gradle.kts" to "b", "LEIAME.md" to "c"))

        assertEquals(mapOf("Main.kt" to "a"), request.sources)
        assertEquals("b", request.buildScript)
    }
}
