package dev.playground.app.examples

import dev.playground.app.presentation.CompileRequest
import dev.playground.app.presentation.PreviewPipeline
import dev.playground.app.presentation.PreviewState
import dev.playground.app.preview.ClassLoaderPreviewLoader
import dev.playground.engine.EmbeddedKotlinCompiler
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertIs

/** Garante que nenhum exemplo de aula chegue quebrado aos alunos. */
class ExampleCatalogTest {

    private val pipeline = PreviewPipeline(EmbeddedKotlinCompiler(), ClassLoaderPreviewLoader())

    @Test
    fun `todos os exemplos compilam e geram preview`() = runBlocking<Unit> {
        ExampleCatalog.all.forEach { example ->
            val result = pipeline.run(CompileRequest.of(example.id, example.files))
            assertIs<PreviewState.Ready>(result.preview, "${example.id}: ${result.diagnostics}")
        }
    }
}
