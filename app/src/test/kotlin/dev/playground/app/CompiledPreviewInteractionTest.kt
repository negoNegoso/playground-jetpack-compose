package dev.playground.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import dev.playground.app.examples.ExampleCatalog
import dev.playground.app.preview.ClassLoaderPreviewLoader
import dev.playground.app.preview.PreviewEntryPoint
import dev.playground.engine.CompilationResult
import dev.playground.engine.EmbeddedKotlinCompiler
import dev.playground.engine.SourceFile
import dev.playground.engine.dependencies.LibraryCatalog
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

    @Test
    fun `exemplo com icones e rotas tipadas mostra a barra com icones`() {
        val example = ExampleCatalog.all.first { it.id == "icones-e-rotas" }
        val sources = example.files.filterKeys { it.endsWith(".kt") }.map { (name, text) -> SourceFile(name, text) }
        val result = runBlocking {
            EmbeddedKotlinCompiler().compile(sources + PreviewEntryPoint.source(), setOf(LibraryCatalog.materialIconsExtended))
        }
        val success = assertIs<CompilationResult.Success>(result, result.diagnostics.joinToString("\n"))
        val content = ClassLoaderPreviewLoader().load(success.outputDir).getOrThrow()

        // Só a tela inicial: a cena de teste não tem ciclo de vida ativo e o NavHost não consegue
        // destruir telas abertas depois ao fechar a cena (a navegação é conferida no app, no regressivo).
        runComposeUiTest {
            setContent { MaterialTheme { content() } }

            onNodeWithText("Bem-vindo! Toque em Perfil.").assertExists()
            onNodeWithText("Perfil").assertExists()
            onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertCountEquals(2)
        }
    }
}
