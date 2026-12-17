package dev.playground.app.crash

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SaveScopeTest {

    @Test
    fun `gravacao que falha nao cancela as proximas e o erro e avisado`() = runBlocking {
        val errors = mutableListOf<Throwable>()
        val scope = saveScope(Dispatchers.Default) { errors += it }

        scope.launch { error("disco cheio") }.join()
        val saved = CompletableDeferred<Unit>()
        scope.launch { saved.complete(Unit) }

        withTimeout(5_000) { saved.await() }
        assertEquals("disco cheio", errors.single().message)
    }

    @Test
    fun `a tela cair nao cancela as gravacoes`() = runBlocking {
        // Como a janela do Compose: o erro vai para o tratador dela e o escopo morre.
        val screen = CoroutineScope(Job() + CoroutineExceptionHandler { _, _ -> })
        val scope = saveScope(Dispatchers.Default) {}

        screen.launch { error("ação não mapeada") }.join()
        screen.cancel()
        val saved = CompletableDeferred<Unit>()
        scope.launch { saved.complete(Unit) }

        withTimeout(5_000) { saved.await() }
        assertTrue(saved.isCompleted)
    }
}
