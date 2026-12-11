package dev.playground.teacher

import dev.playground.teacher.assignment.AssignmentLoader
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AssignmentLoaderTest {
    @Test
    fun `pasta vira enunciado com caminhos relativos e so arquivos de texto`() {
        val dir = Files.createTempDirectory("prova").resolve("Prova 1").createDirectories()
        dir.resolve("Main.kt").writeText("fun App() {}")
        dir.resolve("telas").createDirectories().resolve("Login.kt").writeText("// login")
        dir.resolve("imagem.png").writeText("binário")
        dir.resolve(".git").createDirectories().resolve("config").writeText("x")

        val assignment = AssignmentLoader.load(dir)
        assertEquals("Prova 1", assignment.title)
        assertEquals(setOf("Main.kt", "telas/Login.kt"), assignment.files.keys)
    }

    @Test
    fun `arquivo unico usa o nome como titulo`() {
        val file = Files.createTempDirectory("e").resolve("Exercicio3.kt").also { it.writeText("fun App() {}") }
        val assignment = AssignmentLoader.load(file)
        assertEquals("Exercicio3", assignment.title)
        assertEquals(mapOf("Exercicio3.kt" to "fun App() {}"), assignment.files)
    }

    @Test
    fun `pasta sem arquivos de texto e recusada`() {
        assertFailsWith<IOException> { AssignmentLoader.load(Files.createTempDirectory("vazia")) }
    }
}
