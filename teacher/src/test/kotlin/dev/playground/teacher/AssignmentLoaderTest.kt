package dev.playground.teacher

import dev.playground.classroom.protocol.AssignmentRules
import dev.playground.teacher.assignment.AssignmentLoader
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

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

    @Test
    fun `arquivo unico que nao e de texto e recusado`() {
        val file = Files.createTempDirectory("e").resolve("foto.png").also { it.writeText("binário") }
        assertFailsWith<IOException> { AssignmentLoader.load(file) }
    }

    @Test
    fun `pasta grande demais e recusada sem ler tudo`() {
        val dir = Files.createTempDirectory("home")
        repeat(AssignmentRules.MAX_FILES + 30) { dir.resolve("A$it.kt").writeText("x") }
        assertFailsWith<IOException> { AssignmentLoader.load(dir) }

        val big = Files.createTempDirectory("grande").resolve("Main.kt")
        big.writeText("x".repeat(AssignmentRules.MAX_TOTAL_CHARS + 1))
        assertFailsWith<IOException> { AssignmentLoader.load(big) }
    }

    @Test
    fun `envia so o que o aluno vai aceitar`() {
        val dir = Files.createTempDirectory("lista")
        dir.resolve("Main.kt").writeText("fun App() {}")
        dir.resolve("NUL.kt").writeText("x") // nome que o Windows recusa
        assertEquals(setOf("Main.kt"), AssignmentLoader.load(dir).files.keys)
    }

    @Test
    fun `subpasta ilegivel ou oculta nao impede o envio`() {
        val dir = Files.createTempDirectory("lista")
        dir.resolve("Main.kt").writeText("fun App() {}")
        val locked = dir.resolve("bloqueada").createDirectories()
        locked.resolve("X.kt").writeText("x")
        locked.toFile().setReadable(false)
        try {
            // Como root a pasta continua legível; no CI (usuário comum) ela é pulada.
            assertTrue("Main.kt" in AssignmentLoader.load(dir).files.keys)
        } finally {
            locked.toFile().setReadable(true)
        }
    }

    @Test
    fun `pasta com muitos nomes invalidos e recusada em vez de cortar arquivos`() {
        val dir = Files.createTempDirectory("lista")
        repeat(AssignmentRules.MAX_FILES * 4 + 10) { dir.resolve("a$it?.kt").also { f -> runCatching { f.writeText("x") } } }
        dir.resolve("Main.kt").writeText("fun App() {}")
        val written = Files.list(dir).use { it.count() }
        if (written > AssignmentRules.MAX_FILES * 4) assertFailsWith<IOException> { AssignmentLoader.load(dir) }
    }
}
