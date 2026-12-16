package dev.playground.app.classroom

import dev.playground.classroom.protocol.ExamQuestionInfo
import dev.playground.classroom.student.ExamView
import kotlin.test.Test
import kotlin.test.assertEquals

class ProvisionalExamFilesTest {
    @Test
    fun questoesViramArquivosAchatadosComoAntes() {
        val view = ExamView(
            examId = "p1",
            title = "Prova 1",
            questions = listOf(
                ExamQuestionInfo("essay", "Explique.", emptyMap(), image = null),
                ExamQuestionInfo("practical", "Programe.", mapOf("Main.kt" to "x", "telas/Home.kt" to "y"), image = null),
            ),
            endsAtMillis = null,
            serverNowMillis = 0L,
            startedAtMillis = 0L,
            receivedAtMillis = 0L,
        )
        assertEquals(
            mapOf("questao-1.md" to "Explique.", "questao-2.md" to "Programe.", "questao-2/Main.kt" to "x", "questao-2/telas/Home.kt" to "y"),
            provisionalExamFiles(view),
        )
    }
}
