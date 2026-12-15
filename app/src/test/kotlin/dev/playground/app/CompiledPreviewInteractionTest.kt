package dev.playground.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import dev.playground.app.examples.ExampleCatalog
import dev.playground.app.preview.ClassLoaderPreviewLoader
import dev.playground.app.preview.PreviewEntryPoint
import dev.playground.engine.CompilationResult
import dev.playground.engine.EmbeddedKotlinCompiler
import dev.playground.engine.SourceFile
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertIs

/**
 * Teste ponta a ponta do motor: compila o código de exemplo com o compilador
 * embutido, carrega via ClassLoader e verifica clique, estado e animação.
 */
@OptIn(ExperimentalTestApi::class)
class CompiledPreviewInteractionTest {

    @Test
    fun `codigo compilado em runtime responde a clique e atualiza estado`() {
        val result = runBlocking {
            EmbeddedKotlinCompiler().compile(
                listOf(SourceFile("Main.kt", ExampleCatalog.default.files.getValue("Main.kt")), PreviewEntryPoint.source()),
            )
        }
        val success = assertIs<CompilationResult.Success>(result, result.diagnostics.joinToString("\n"))
        val content = ClassLoaderPreviewLoader().load(success.outputDir).getOrThrow()
        println("Tempo de compilação (frio): ${success.durationMillis} ms")

        runComposeUiTest {
            setContent { MaterialTheme { content() } }

            onNodeWithText("Cliques: 0").assertExists()
            onNodeWithText("Você chegou a 3!").assertDoesNotExist()

            repeat(3) { onNodeWithText("Clique aqui").performClick() }

            onNodeWithText("Cliques: 3").assertExists()
            onNodeWithText("Você chegou a 3!").assertExists()
        }
    }
}
