package dev.playground.app.workspace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WorkspaceTest {

    private val snapshot = WorkspaceSnapshot(
        files = mapOf(
            "Solto.kt" to "a",
            "aula1/Main.kt" to "b",
            "aula1/telas/Home.kt" to "c",
            "aula2/Main.kt" to "d",
        ),
        folders = setOf("aula1", "aula1/telas", "aula2", "vazia"),
    )

    @Test
    fun `projeto de um arquivo inclui so os arquivos da mesma pasta de primeiro nivel`() {
        assertEquals(mapOf("Main.kt" to "b", "telas/Home.kt" to "c"), snapshot.projectSources("aula1/telas/Home.kt"))
        assertEquals(mapOf("Solto.kt" to "a"), snapshot.projectSources("Solto.kt"))
    }

    @Test
    fun `renomear pasta move tudo que esta dentro`() {
        val renamed = WorkspaceOperations.rename(snapshot, "aula1", "revisao")

        assertEquals(setOf("Solto.kt", "revisao/Main.kt", "revisao/telas/Home.kt", "aula2/Main.kt"), renamed.files.keys)
        assertEquals(setOf("revisao", "revisao/telas", "aula2", "vazia"), renamed.folders)
    }

    @Test
    fun `excluir pasta nao afeta pasta com prefixo parecido`() {
        val withSimilar = snapshot.copy(files = snapshot.files + ("aula10/Main.kt" to "x"))

        val result = WorkspaceOperations.delete(withSimilar, "aula1")

        assertEquals(setOf("Solto.kt", "aula2/Main.kt", "aula10/Main.kt"), result.files.keys)
    }

    @Test
    fun `arvore mostra pastas antes de arquivos e respeita pastas fechadas`() {
        val rows = FileTree.rows(snapshot, expanded = setOf("aula1"))

        assertEquals(
            listOf("aula1", "aula1/telas", "aula1/Main.kt", "aula2", "vazia", "Solto.kt"),
            rows.map { it.path },
        )
        assertEquals(1, rows.first { it.path == "aula1/Main.kt" }.depth)
    }

    @Test
    fun `valida nomes digitados pelo aluno`() {
        assertNull(WorkspacePaths.validateName("Tela Inicial"))
        assertNotNull(WorkspacePaths.validateName(""))
        assertNotNull(WorkspacePaths.validateName("a/b"))
        assertNotNull(WorkspacePaths.validateName(".oculto"))
        assertEquals("Home.kt", WorkspacePaths.asKotlinFileName("Home"))
    }

    @Test
    fun `nome de pasta a partir do titulo do enunciado`() {
        assertEquals("lista-1-navegacao", WorkspacePaths.slugOf("Lista 1 — Navegação"))
        assertEquals("enunciado", WorkspacePaths.slugOf("!!! ???"))
        assertEquals("enunciado", WorkspacePaths.slugOf(""))
        assertEquals("enunciado-aux", WorkspacePaths.slugOf("AUX")) // nome reservado no Windows
        assertEquals("enunciado-com1", WorkspacePaths.slugOf("com 1".replace(" ", "")))
        val long = WorkspacePaths.slugOf("a".repeat(39) + " bbbb")
        assertEquals("a".repeat(39), long)
    }
}
