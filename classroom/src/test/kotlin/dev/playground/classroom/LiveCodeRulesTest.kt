package dev.playground.classroom

import dev.playground.classroom.protocol.ClassroomProtocol
import dev.playground.classroom.protocol.DiagnosticSeverity
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.LiveCodeRules
import dev.playground.classroom.protocol.LiveDiagnostic
import dev.playground.classroom.protocol.StudentMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LiveCodeRulesTest {
    private fun code(files: Map<String, String>, active: String? = files.keys.firstOrNull(), diagnostics: List<LiveDiagnostic> = emptyList()) =
        LiveCode(project = "aula", activeFile = active, files = files, diagnostics = diagnostics)

    @Test
    fun `projeto dentro dos limites passa inteiro`() {
        val c = code(mapOf("Main.kt" to "fun App() {}", "telas/Home.kt" to "// home"))
        assertEquals(c, LiveCodeRules.fit(c))
    }

    @Test
    fun `projeto grande demais manda so o arquivo ativo`() {
        val c = code((1..60).associate { "A$it.kt" to "x" } + ("Main.kt" to "fun App() {}"), active = "Main.kt")
        assertEquals(setOf("Main.kt"), LiveCodeRules.fit(c).files.keys)
    }

    @Test
    fun `arquivo ativo gigante e cortado`() {
        val fitted = LiveCodeRules.fit(code(mapOf("Main.kt" to "x".repeat(600_000))))
        assertEquals(500_000, fitted.files["Main.kt"]!!.length)
    }

    @Test
    fun `problemas sao limitados`() {
        val many = List(300) { LiveDiagnostic(DiagnosticSeverity.Error, "e".repeat(1_000), "Main.kt", it) }
        val fitted = LiveCodeRules.fit(code(mapOf("Main.kt" to ""), diagnostics = many))
        assertEquals(200, fitted.diagnostics.size)
        assertTrue(fitted.diagnostics.all { it.message.length == 500 })
    }

    @Test
    fun `mensagens novas fazem ida e volta no JSON`() {
        val messages = listOf(
            StudentMessage.CodeChanged(
                code(mapOf("Main.kt" to "fun App() {}"), diagnostics = listOf(LiveDiagnostic(DiagnosticSeverity.Warning, "w", "Main.kt", 1, 2))),
            ),
            StudentMessage.PreviewFrame("iVBORw0KGgo=", 10, 20),
            StudentMessage.LiveStopped,
        )
        messages.forEach { message ->
            val line = ClassroomProtocol.json.encodeToString(StudentMessage.serializer(), message)
            assertEquals(message, ClassroomProtocol.json.decodeFromString(StudentMessage.serializer(), line))
        }
    }
}
