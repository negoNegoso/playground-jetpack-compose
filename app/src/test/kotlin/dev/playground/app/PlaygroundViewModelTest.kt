package dev.playground.app

import dev.playground.app.presentation.PlaygroundViewModel
import dev.playground.app.presentation.PreviewState
import dev.playground.engine.CompilationResult
import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity
import dev.playground.engine.SourceCompiler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class PlaygroundViewModelTest {

    private val generatedError = Diagnostic(Severity.ERROR, "interno", file = "PlaygroundGeneratedEntry.kt")
    private val userError = Diagnostic(Severity.ERROR, "tipo errado", file = "Main.kt", line = 2, column = 5)

    @Test
    fun `sucesso gera preview pronto`() = runTest {
        var compilations = 0
        val compiler = SourceCompiler { compilations++; CompilationResult.Success(Path.of("."), emptyList(), 10) }
        val vm = PlaygroundViewModel("a", compiler, { Result.success({}) }, backgroundScope, debounceMillis = 100)

        settle()

        assertIs<PreviewState.Ready>(vm.state.value.preview)
        assertEquals(1, compilations)
    }

    @Test
    fun `edicoes rapidas compilam uma vez so`() = runTest {
        var compilations = 0
        val compiler = SourceCompiler { compilations++; CompilationResult.Success(Path.of("."), emptyList(), 10) }
        val vm = PlaygroundViewModel("a", compiler, { Result.success({}) }, backgroundScope, debounceMillis = 100)
        settle()

        vm.onCodeChange("ab"); vm.onCodeChange("abc"); vm.onCodeChange("abcd")
        settle()

        assertEquals(2, compilations)
    }

    @Test
    fun `erro de compilacao esconde diagnosticos do arquivo gerado`() = runTest {
        val compiler = SourceCompiler { CompilationResult.Failure(listOf(userError, generatedError), 10) }
        val vm = PlaygroundViewModel("a", compiler, { error("não deveria carregar") }, backgroundScope, 100)

        settle()

        assertEquals(PreviewState.CompileError(1), vm.state.value.preview)
        assertEquals(listOf(userError), vm.state.value.diagnostics)
    }

    @Test
    fun `crash no preview vira erro de execucao`() = runTest {
        val compiler = SourceCompiler { CompilationResult.Success(Path.of("."), emptyList(), 10) }
        val vm = PlaygroundViewModel("a", compiler, { Result.success({}) }, backgroundScope, 100)
        settle()

        vm.onPreviewCrashed(IllegalStateException("boom"))

        assertEquals(PreviewState.RuntimeError("IllegalStateException: boom"), vm.state.value.preview)
    }

    /** O debounce roda no backgroundScope, que o advanceUntilIdle ignora: avançamos o relógio manualmente. */
    private fun TestScope.settle() {
        advanceTimeBy(1_000)
        runCurrent()
    }
}
