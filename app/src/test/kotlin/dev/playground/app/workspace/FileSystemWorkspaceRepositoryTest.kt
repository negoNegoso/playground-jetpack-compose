package dev.playground.app.workspace

import java.nio.file.Files
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class FileSystemWorkspaceRepositoryTest {

    private val root = Files.createTempDirectory("workspace-test")
    private val repository = FileSystemWorkspaceRepository(root)

    @Test
    fun `grava, renomeia, exclui e recarrega do disco`() {
        repository.writeFile("aula/Main.kt", "fun App() {}")
        repository.createFolder("aula/vazia")
        repository.rename("aula", "revisao")

        assertEquals("fun App() {}", root.resolve("revisao/Main.kt").readText())
        assertEquals(
            WorkspaceSnapshot(mapOf("revisao/Main.kt" to "fun App() {}"), setOf("revisao", "revisao/vazia")),
            repository.load(),
        )

        repository.delete("revisao")
        assertFalse(root.resolve("revisao").exists())
    }

    @Test
    fun `gravar troca o arquivo inteiro de uma vez e nao deixa temporario`() {
        repository.createFile("aula/Main.kt", "versão longa do arquivo do aluno")

        repository.writeFile("aula/Main.kt", "curta")

        assertEquals("curta", root.resolve("aula/Main.kt").readText())
        assertEquals(listOf("Main.kt"), root.resolve("aula").toFile().list()!!.toList())
    }

    @Test
    fun `arquivo com nome no limite do sistema continua sendo gravado`() {
        val name = "a".repeat(250) + ".kt"
        repository.createFile("aula/$name", "")

        repository.writeFile("aula/$name", "fun App() {}")

        assertEquals("fun App() {}", root.resolve("aula/$name").readText())
    }

    @Test
    fun `impede escrita fora da pasta do workspace`() {
        assertFailsWith<IllegalArgumentException> { repository.writeFile("../fora.kt", "x") }
    }

    @Test
    fun `arquivos de texto do enunciado continuam depois de reiniciar`() {
        repository.writeFile("lista/LEIAME.md", "leia")
        repository.writeFile("lista/Main.kt", "fun App() {}")
        root.resolve("lista/foto.png").toFile().writeBytes(byteArrayOf(1, 2, 3))

        assertEquals(setOf("lista/LEIAME.md", "lista/Main.kt"), repository.load().files.keys)
    }

    @Test
    fun `arquivo de texto enorme nao impede o playground de abrir`() {
        repository.writeFile("aula/Main.kt", "fun App() {}")
        root.resolve("aula/dados.csv").toFile().writeText("x".repeat(2_000_000))

        assertEquals(setOf("aula/Main.kt"), repository.load().files.keys)
    }

    @Test
    fun `criar arquivo nunca sobrescreve o que ja esta no disco`() {
        repository.writeFile("contador/Main.kt", "trabalho do aluno")
        assertFailsWith<java.nio.file.FileAlreadyExistsException> { repository.createFile("contador/Main.kt", "exemplo") }
        assertEquals("trabalho do aluno", root.resolve("contador/Main.kt").readText())

        repository.createFile("novo/Main.kt", "ok")
        assertEquals("ok", root.resolve("novo/Main.kt").readText())
    }

    @Test
    fun `pasta do workspace invalida nao quebra a criacao do repositorio`() {
        val file = Files.createTempFile("nao-e-pasta", ".txt")
        val broken = FileSystemWorkspaceRepository(file) // antes: exceção ao abrir o playground
        assertFailsWith<java.io.IOException> { broken.load() }
    }

    @Test
    fun `pasta do workspace pode ser um atalho (link simbolico)`() {
        repository.writeFile("aula/Main.kt", "fun App() {}")
        val link = Files.createTempDirectory("links").resolve("ComposePlayground")
        Files.createSymbolicLink(link, root)

        assertEquals(setOf("aula/Main.kt"), FileSystemWorkspaceRepository(link).load().files.keys)
    }

    @Test
    fun `renomear so trocando maiusculas muda o nome no disco`() {
        repository.writeFile("aula/Tela.kt", "x")
        repository.rename("aula/Tela.kt", "aula/tela.kt")

        assertEquals(setOf("aula/tela.kt"), repository.load().files.keys)
    }

    @Test
    fun `renomear para arquivo que ja existe falha sem perder nenhum dos dois`() {
        if (isCaseInsensitive()) return // Mac/Windows: os dois nomes são o mesmo arquivo
        repository.writeFile("aula/Tela.kt", "1")
        repository.writeFile("aula/tela.kt", "2")
        assertFailsWith<java.nio.file.FileAlreadyExistsException> { repository.rename("aula/Tela.kt", "aula/tela.kt") }

        assertEquals(mapOf("aula/Tela.kt" to "1", "aula/tela.kt" to "2"), repository.load().files)
    }

    private fun isCaseInsensitive(): Boolean {
        val probe = Files.createTempDirectory("caixa")
        probe.resolve("a").toFile().writeText("x")
        return probe.resolve("A").exists()
    }
}
