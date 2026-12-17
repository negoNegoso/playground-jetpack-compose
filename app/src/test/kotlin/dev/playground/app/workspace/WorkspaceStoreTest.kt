package dev.playground.app.workspace

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceStoreTest {

    /** Disco que recusa tudo (nome inválido no Windows, disco cheio, permissão...). */
    private class FailingRepository : WorkspaceRepository {
        override fun load() = WorkspaceSnapshot()
        override fun writeFile(path: String, content: String) = throw java.nio.file.FileSystemException(path)
        override fun createFile(path: String, content: String) = throw java.nio.file.FileSystemException(path)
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

    @Test
    fun `digitando sem parar grava no disco pelo menos a cada 2 s`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("aula/Main.kt" to ""), setOf("aula")))
        val store = WorkspaceStore(disk, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        // Uma tecla a cada 100 ms por 2,5 s: a pausa de 300 ms nunca chega.
        repeat(25) { key ->
            store.updateFile("aula/Main.kt", "x".repeat(key + 1))
            advanceTimeBy(100)
            runCurrent()
        }

        assertEquals("x".repeat(20), disk.snapshot.files["aula/Main.kt"], "aos 2 s grava o que havia, sem esperar a pausa")
        advanceTimeBy(300)
        runCurrent()
        assertEquals("x".repeat(25), disk.snapshot.files["aula/Main.kt"], "a pausa grava o resto")
    }

    @Test
    fun `gravar tudo agora nao regrava o que ja esta no disco`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("aula/Main.kt" to ""), setOf("aula")))
        val writes = mutableListOf<String>()
        val counting = object : WorkspaceRepository by disk {
            override fun writeFile(path: String, content: String) {
                writes += path
                disk.writeFile(path, content)
            }
        }
        val store = WorkspaceStore(counting, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        store.updateFile("aula/Main.kt", "pronto")
        advanceTimeBy(5_000)
        runCurrent()
        store.flushAll()

        assertEquals(listOf("aula/Main.kt"), writes, "ao fechar o app, arquivo já gravado não é reescrito")
    }

    @Test
    fun `arquivo criado que ja existia no disco sai da memoria e nao e sobrescrito depois`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("contador/Main.kt" to "trabalho do aluno"), setOf("contador")))
        val blind = object : WorkspaceRepository by disk {
            override fun load() = WorkspaceSnapshot() // leitura falhou: a memória não sabe do arquivo
        }
        val store = WorkspaceStore(blind, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))
        val failures = mutableListOf<Throwable>()
        backgroundScope.launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { store.writeFailures.collect { failures += it } }

        store.createFile("contador/Main.kt", "exemplo")
        runCurrent()
        store.updateFile("contador/Main.kt", "exemplo editado")
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals("trabalho do aluno", disk.snapshot.files["contador/Main.kt"])
        assertEquals(null, store.snapshot.value.files["contador/Main.kt"])
        assertEquals(1, failures.size)
    }

    @Test
    fun `renomear para nome que so muda maiusculas de outro arquivo e recusado`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("a/Main.kt" to "1", "a/Tela.kt" to "2"), setOf("a")))
        val store = WorkspaceStore(disk, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        assertEquals("Já existe um item com esse nome.", store.rename("a/Tela.kt", "a/main.kt"))
        assertEquals(null, store.rename("a/Tela.kt", "a/tela.kt")) // o mesmo arquivo, só trocando maiúsculas
    }

    @Test
    fun `renomear recusado pelo disco volta atras na memoria`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("a/Tela.kt" to "2"), setOf("a")))
        val refusing = object : WorkspaceRepository by disk {
            override fun rename(from: String, to: String) = throw java.nio.file.FileAlreadyExistsException(to)
        }
        val store = WorkspaceStore(refusing, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        store.rename("a/Tela.kt", "a/Grande.kt") // existe no disco, mas a memória não sabia
        runCurrent()
        store.updateFile("a/Grande.kt", "editado")
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(setOf("a/Tela.kt"), store.snapshot.value.files.keys)
        assertEquals(mapOf("a/Tela.kt" to "2"), disk.snapshot.files)
    }

    @Test
    fun `criar pasta ou arquivo que so muda maiusculas e recusado`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("Pasta/Main.kt" to "1"), setOf("Pasta")))
        val store = WorkspaceStore(disk, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        assertEquals("Já existe um item com esse nome.", store.createFolder("pasta"))
        assertEquals("Já existe um item com esse nome.", store.createFile("Pasta/main.kt"))
    }

    @Test
    fun `renomear so maiusculas nao passa por cima de outro arquivo com o nome exato`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("a/Tela.kt" to "1", "a/tela.kt" to "2"), setOf("a")))
        val store = WorkspaceStore(disk, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))

        assertEquals("Já existe um item com esse nome.", store.rename("a/Tela.kt", "a/tela.kt"))
        assertEquals(mapOf("a/Tela.kt" to "1", "a/tela.kt" to "2"), store.snapshot.value.files)
    }

    @Test
    fun `pasta travada so le edicao criacao renomear e apagar nao mudam nada`() = runTest {
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(mapOf("prova/Main.kt" to "resposta"), setOf("prova")))
        val store = WorkspaceStore(disk, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))
        store.lockFolder("prova")

        store.updateFile("prova/Main.kt", "mudou")
        assertTrue(store.createFile("prova/Novo.kt", "x") != null)
        assertTrue(store.rename("prova/Main.kt", "prova/Outro.kt") != null)
        store.delete("prova/Main.kt")
        store.flushAll()
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals("resposta", disk.snapshot.files["prova/Main.kt"])
        assertEquals("resposta", store.snapshot.value.files["prova/Main.kt"])
        assertFalse(store.snapshot.value.files.containsKey("prova/Novo.kt"))
    }

    /** Achado 4 da revisão final: durante a prova, a árvore não renomeia nem apaga as pastas e respostas da prova. */
    @Test
    fun `estrutura da prova nao e renomeada nem apagada mas o projeto continua livre`() = runTest {
        val files = mapOf("prova/questao-1.md" to "resposta", "prova-questao-2/Main.kt" to "m", "prova-questao-2/Tela.kt" to "t")
        val disk = InMemoryWorkspaceRepository(WorkspaceSnapshot(files, setOf("prova", "prova-questao-2")))
        val store = WorkspaceStore(disk, backgroundScope, ioDispatcher = StandardTestDispatcher(testScheduler))
        store.protectStructure(listOf("prova", "prova/questao-1.md", "prova-questao-2"))

        assertEquals(EXAM_STRUCTURE_MESSAGE, store.rename("prova", "outra"))
        assertEquals(EXAM_STRUCTURE_MESSAGE, store.rename("prova-questao-2", "minha"))
        assertEquals(EXAM_STRUCTURE_MESSAGE, store.rename("prova/questao-1.md", "prova/q.md"))
        assertEquals(EXAM_STRUCTURE_MESSAGE, store.delete("prova"))
        assertEquals(EXAM_STRUCTURE_MESSAGE, store.delete("prova/questao-1.md"))
        assertEquals(EXAM_STRUCTURE_MESSAGE, store.delete("prova-questao-2"))
        // Dentro do projeto da prática o aluno segue livre.
        assertNull(store.rename("prova-questao-2/Tela.kt", "prova-questao-2/Login.kt"))
        assertNull(store.delete("prova-questao-2/Main.kt"))
        store.flushAll()
        advanceTimeBy(1_000)
        runCurrent()

        assertEquals(setOf("prova/questao-1.md", "prova-questao-2/Login.kt"), disk.snapshot.files.keys)
        assertEquals(setOf("prova", "prova-questao-2"), store.snapshot.value.folders)
    }
}
