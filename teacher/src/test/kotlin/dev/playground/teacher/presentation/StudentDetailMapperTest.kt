package dev.playground.teacher.presentation

import dev.playground.classroom.protocol.DiagnosticSeverity
import dev.playground.classroom.protocol.LiveCode
import dev.playground.classroom.protocol.LiveDiagnostic
import dev.playground.classroom.teacher.LiveWork
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StudentCardUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StudentDetailMapperTest {
    private val card = StudentCardUiState(
        id = "lab-01",
        title = "LAB-01",
        subtitle = "2026/2",
        statusText = "Conectado",
        statusTone = PillTone.Success,
        presenceText = "agora",
        isOnline = true,
        liveText = "Último preview que funcionou",
    )

    @Test
    fun `codigo ao vivo vira arquivos ordenados e problemas com local`() {
        val code = LiveCode(
            project = "aula",
            activeFile = "b/Main.kt",
            files = mapOf("b/Main.kt" to "fun main() {}", "a/Tela.kt" to "@Composable fun Tela() {}"),
            diagnostics = listOf(
                LiveDiagnostic(DiagnosticSeverity.Error, "Unresolved reference", file = "b/Main.kt", line = 3),
                LiveDiagnostic(DiagnosticSeverity.Warning, "Unused", file = "a/Tela.kt"),
                LiveDiagnostic(DiagnosticSeverity.Warning, "Geral"),
            ),
        )

        val detail = StudentDetailMapper.map(card, LiveWork(code = code))

        assertEquals(listOf("a/Tela.kt", "b/Main.kt"), detail.files)
        assertEquals("b/Main.kt", detail.activeFile)
        assertEquals(
            listOf(
                ProblemUiState("Unresolved reference", "b/Main.kt:3", isError = true),
                ProblemUiState("Unused", "a/Tela.kt", isError = false),
                ProblemUiState("Geral", null, isError = false),
            ),
            detail.problems,
        )
        assertEquals("Último preview que funcionou", detail.previewText)
        assertNull(detail.emptyText)
    }

    @Test
    fun `sem codigo explica o motivo`() {
        assertEquals("O aluno ainda não abriu nenhum arquivo .kt.", StudentDetailMapper.map(card, null).emptyText)
        val stopped = StudentDetailMapper.map(card, LiveWork(isStopped = true))
        assertEquals("O aviso \"Professor acompanhando\" está desligado: o aluno não envia o código.", stopped.emptyText)
        assertEquals(emptyList(), stopped.files)
    }
}
