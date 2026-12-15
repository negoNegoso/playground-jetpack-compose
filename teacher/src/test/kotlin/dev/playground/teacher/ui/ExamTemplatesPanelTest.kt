package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.presentation.ExamTemplateRow
import dev.playground.teacher.ui.components.ExamTemplatesPanel
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ExamTemplatesPanelTest {
    private val rows = listOf(
        ExamTemplateRow("t1", "Prova 1 · Listas", "1 h", "3"),
        ExamTemplateRow("t2", "Prova 2 · Layouts", "Sem horário", "4"),
    )

    @Test
    fun janelaPequenaMostraAsAcoesDeCadaProva() = runComposeUiTest {
        var applied: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) {
                    ExamTemplatesPanel(rows, onApply = { applied = it }, onEdit = {}, onDuplicate = {}, onNew = {})
                }
            }
        }
        onAllNodesWithText("Aplicar").assertCountEquals(2)
        onAllNodesWithText("Editar").assertCountEquals(2)
        onAllNodesWithText("Duplicar").assertCountEquals(2)
        onNodeWithText("Prova 2 · Layouts").assertIsDisplayed()
        onAllNodesWithText("Aplicar")[1].performClick()
        assertEquals("t2", applied)
    }

    @Test
    fun janelaGrandeMostraAsMesmasAcoes() = runComposeUiTest {
        var duplicated: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) {
                    ExamTemplatesPanel(rows, onApply = {}, onEdit = {}, onDuplicate = { duplicated = it }, onNew = {})
                }
            }
        }
        onAllNodesWithText("Duplicar").assertCountEquals(2)
        onAllNodesWithText("Duplicar")[0].performClick()
        assertEquals("t1", duplicated)
    }

    @Test
    fun janelaPequenaListaVaziaTemRespiroNaBorda() = runComposeUiTest {
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) { ExamTemplatesPanel(emptyList(), onApply = {}, onEdit = {}, onDuplicate = {}, onNew = {}) }
            }
        }
        onNodeWithText("Nenhuma prova cadastrada ainda.").assertLeftPositionInRootIsEqualTo(16.dp)
    }
}
