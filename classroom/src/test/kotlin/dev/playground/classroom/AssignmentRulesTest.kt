package dev.playground.classroom

import dev.playground.classroom.protocol.Assignment
import dev.playground.classroom.protocol.AssignmentRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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
    fun `enunciado sanitizado mantem so arquivos seguros`() {
        val clean = AssignmentRules.sanitize(Assignment("  Lista 1  ", mapOf("Main.kt" to "fun App() {}", "../fora.kt" to "x")))
        assertEquals("Lista 1", clean.title)
        assertEquals(setOf("Main.kt"), clean.files.keys)
    }
}
