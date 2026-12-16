package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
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
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ExamTemplatesPanelTest {
    private val rows = listOf(
        ExamTemplateRow("t1", "Prova 1 · Listas", "1 h", "2 dissertativas · 1 prática", incompleteText = null),
        ExamTemplateRow("t2", "Prova 2 · Layouts", "Sem horário", "1 dissertativa · 1 prática", incompleteText = null),
    )
    private val legacy = ExamTemplateRow(
        "velha", "Prova antiga", "Sem horário", "0 dissertativas · 1 prática",
        incompleteText = "Incompleta: falta a questão dissertativa",
    )

    @Test
    fun janelaPequenaMostraAsAcoesDeCadaProva() = runComposeUiTest {
        var applied: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) {
                    ExamTemplatesPanel(rows, onApply = { applied = it }, onEdit = {}, onDuplicate = {}, onNew = {}, onPreview = {})
                }
            }
        }
        onAllNodesWithText("Aplicar…").assertCountEquals(2)
        onAllNodesWithText("Editar").assertCountEquals(2)
        onAllNodesWithText("Duplicar").assertCountEquals(2)
        onNodeWithText("Prova 2 · Layouts").assertIsDisplayed()
        onAllNodesWithText("Aplicar…")[1].performClick()
        assertEquals("t2", applied)
    }

    @Test
    fun janelaGrandeMostraAsMesmasAcoes() = runComposeUiTest {
        var duplicated: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) {
                    ExamTemplatesPanel(rows, onApply = {}, onEdit = {}, onDuplicate = { duplicated = it }, onNew = {}, onPreview = {})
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
                Box(Modifier.width(360.dp)) {
                    ExamTemplatesPanel(emptyList(), onApply = {}, onEdit = {}, onDuplicate = {}, onNew = {}, onPreview = {})
                }
            }
        }
        onNodeWithText("Nenhuma prova cadastrada ainda.").assertLeftPositionInRootIsEqualTo(16.dp)
    }

    @Test
    fun provaLegadaEmJanelaPequenaMostraIncompletaETrocaAplicarPorEditar() = runComposeUiTest { legacyRow(360) }

    @Test
    fun provaLegadaEmJanelaGrandeMostraIncompletaETrocaAplicarPorEditar() = runComposeUiTest { legacyRow(1280) }

    private fun ComposeUiTest.legacyRow(width: Int) {
        var edited: String? = null
        var applied: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(width.dp)) {
                    ExamTemplatesPanel(
                        listOf(legacy), onApply = { applied = it }, onEdit = { edited = it }, onDuplicate = {}, onNew = {}, onPreview = {},
                    )
                }
            }
        }
        onNodeWithText("Incompleta: falta a questão dissertativa").assertIsDisplayed()
        onAllNodesWithText("Aplicar…").assertCountEquals(0)
        onAllNodesWithText("Editar").assertCountEquals(1)
        onNodeWithText("Editar").performClick()
        assertEquals("velha", edited)
        assertNull(applied)
    }

    @Test
    fun verComoOAlunoEmJanelaPequenaAbreAPreviaDaProva() = runComposeUiTest { previewButton(360) }

    @Test
    fun verComoOAlunoEmJanelaGrandeAbreAPreviaDaProva() = runComposeUiTest { previewButton(1280) }

    private fun ComposeUiTest.previewButton(width: Int) {
        var previewed: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(width.dp)) {
                    ExamTemplatesPanel(rows + legacy, onApply = {}, onEdit = {}, onDuplicate = {}, onNew = {}, onPreview = { previewed = it })
                }
            }
        }
        // A prova incompleta também tem prévia: é onde o professor vê o que falta.
        onAllNodesWithText("Ver como o aluno").assertCountEquals(3)
        onAllNodesWithText("Ver como o aluno")[1].performClick()
        assertEquals("t2", previewed)
    }

    @Test
    fun linhaMostraAComposicao() = runComposeUiTest {
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) { ExamTemplatesPanel(rows, onApply = {}, onEdit = {}, onDuplicate = {}, onNew = {}, onPreview = {}) }
            }
        }
        onNodeWithText("2 dissertativas · 1 prática").assertIsDisplayed()
    }
}
