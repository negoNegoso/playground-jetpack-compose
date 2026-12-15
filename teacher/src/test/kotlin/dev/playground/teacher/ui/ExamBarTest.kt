package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ExamBarUiState
import dev.playground.designsystem.components.ExamBar
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ExamBarTest {
    private val state = ExamBarUiState(
        examId = "p2", title = "Prova 2 · Layouts", timeText = "Faltam 10:00",
        deliveriesText = "Entregas: 1 de 4 conectados", isTimed = true, isEnded = false,
    )

    @Test
    fun janelaPequenaMostraOTituloEAsAcoesDaProva() = runComposeUiTest {
        var extended = 0
        var ended = 0
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) { ExamBar(state, onExtend = { extended++ }, onEnd = { ended++ }) }
            }
        }
        onNodeWithText("Prova 2 · Layouts").assertIsDisplayed()
        onNodeWithText("Encerrar prova").performClick()
        assertEquals(1, ended)
        assertEquals(0, extended)
    }

    @Test
    fun janelaGrandeMostraOTempoEAsEntregas() = runComposeUiTest {
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) { ExamBar(state, onExtend = {}, onEnd = {}) }
            }
        }
        onNodeWithText("Faltam 10:00").assertIsDisplayed()
        onNodeWithText("Entregas: 1 de 4 conectados").assertIsDisplayed()
    }
}
