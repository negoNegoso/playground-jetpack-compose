package dev.playground.app.workspace

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceStoreTest {

    /** Disco que recusa tudo (nome inválido no Windows, disco cheio, permissão...). */
    private class FailingRepository : WorkspaceRepository {
        override fun load() = WorkspaceSnapshot()
        override fun writeFile(path: String, content: String) = throw java.nio.file.FileSystemException(path)
        override fun createFolder(path: String) = throw java.nio.file.FileSystemException(path)
        override fun rename(from: String, to: String) = throw java.nio.file.FileSystemException(from)
        override fun delete(path: String) = throw java.nio.file.FileSystemException(path)
    }

    @Test
    fun `erro ao gravar no disco nao derruba o app`() = runTest {
        // Uma exceção solta no backgroundScope falharia este teste (como fecharia a janela do app).
        val store = WorkspaceStore(FailingRepository(), backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        store.createFile("aula/Main.kt", "fun App() {}")
        store.updateFile("aula/Main.kt", "fun App() { }")
        store.createFolder("aula/vazia")
        store.rename("aula", "revisao")
        store.delete("revisao")
        store.flushAll()
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(WorkspaceSnapshot(), store.snapshot.value)
    }
}
