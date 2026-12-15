package dev.playground.classroom

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssignmentRulesTest {
    @Test
    fun `caminhos perigosos sao descartados`() {
        listOf("../x.kt", "/etc/passwd", "C:/Windows/x", "a/../../b", ".git/config", "").forEach {
            assertNull(AssignmentRules.safePath(it), it)
        }
        assertEquals("telas/Login.kt", AssignmentRules.safePath("telas\\Login.kt"))
        assertEquals("Main.kt", AssignmentRules.safePath("./Main.kt"))
    }

    @Test
    fun `nomes que o Windows recusa sao descartados`() {
        listOf(
            "a?.kt", "b*.kt", "c<.kt", "d>.kt", "e|.kt", "f\".kt",
            "NUL.kt", "con.txt", "telas/COM1.kt", "lpt9.md", "Aux",
            "pasta./Main.kt", "pasta /Main.kt", "Main.kt ", "Main.kt.",
            "a".repeat(121) + ".kt", (1..30).joinToString("/") { "pasta$it" } + "/Main.kt",
        ).forEach { assertNull(AssignmentRules.safePath(it), it) }
        assertEquals("console/Main.kt", AssignmentRules.safePath("console/Main.kt"))
    }

    @Test
    fun `so aceita arquivos de texto`() {
        listOf("app.exe", "foto.png", "Makefile", "script.sh").forEach { assertNull(AssignmentRules.safePath(it), it) }
        listOf("Main.kt", "build.gradle.kts", "LEIAME.md", "dados.JSON", "notas.txt", "tela.xml", "tabela.csv")
            .forEach { assertEquals(it, AssignmentRules.safePath(it)) }
    }

    @Test
    fun `enunciado sanitizado mantem so arquivos seguros`() {
        val clean = AssignmentRules.sanitize(Assignment("  Lista 1  ", mapOf("Main.kt" to "fun App() {}", "../fora.kt" to "x")))
        assertEquals("Lista 1", clean.title)
        assertEquals(setOf("Main.kt"), clean.files.keys)
    }

    @Test
    fun `arquivo e pasta com o mesmo nome nao convivem`() {
        val fileFirst = AssignmentRules.sanitize(Assignment("t", linkedMapOf("a.kt" to "1", "a.kt/b.kt" to "2")))
        assertEquals(setOf("a.kt"), fileFirst.files.keys)

        val folderFirst = AssignmentRules.sanitize(Assignment("t", linkedMapOf("a.kt/b.kt" to "2", "a.kt" to "1")))
        assertEquals(setOf("a.kt/b.kt"), folderFirst.files.keys)
    }

    @Test
    fun `nomes que so mudam maiusculas viram um so`() {
        val files = linkedMapOf("Main.kt" to "1", "MAIN.kt" to "2", "Telas/A.kt" to "3", "telas.kt/B.kt" to "4", "telas/C.kt" to "5")
        val clean = AssignmentRules.sanitize(Assignment("t", files))
        assertEquals(listOf("Main.kt", "Telas/A.kt", "telas.kt/B.kt"), clean.files.keys.toList())
    }

    @Test
    fun `limites de arquivos e de tamanho`() {
        val many = (1..80).associate { "A$it.kt" to "x" }
        assertEquals(AssignmentRules.MAX_FILES, AssignmentRules.sanitize(Assignment("t", many)).files.size)

        val big = linkedMapOf("A.kt" to "x".repeat(AssignmentRules.MAX_TOTAL_CHARS), "B.kt" to "y")
        assertEquals(setOf("A.kt"), AssignmentRules.sanitize(Assignment("t", big)).files.keys)
        assertTrue(AssignmentRules.sanitize(Assignment("   ", emptyMap())).title == "enunciado")
    }
}
