package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.ui.components.SemestersPanel
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SemestersPanelTest {
    private val semesters = listOf(Semester("s1", "2026/2"), Semester("s2", "2027/1"))

    @Test
    fun janelaPequenaMostraSemestresEAcoes() = runComposeUiTest {
        var renamed: String? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) {
                    SemestersPanel(semesters, onNew = {}, onRename = { renamed = it }, onRemove = {})
                }
            }
        }
        onNodeWithText("2027/1").assertIsDisplayed()
        onAllNodesWithText("Renomear").assertCountEquals(2)
        onAllNodesWithText("Renomear")[1].performClick()
        assertEquals("s2", renamed)
    }

    @Test
    fun janelaGrandeMostraAcaoDeNovoSemestre() = runComposeUiTest {
        var created = false
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) {
                    SemestersPanel(emptyList(), onNew = { created = true }, onRename = {}, onRemove = {})
                }
            }
        }
        onNodeWithText("Nenhum semestre cadastrado ainda.").assertIsDisplayed()
        onNodeWithText("Novo semestre").performClick()
        assertEquals(true, created)
    }

    @Test
    fun janelaPequenaListaVaziaTemRespiroNaBorda() = runComposeUiTest {
        setContent { AcademicTheme { Box(Modifier.width(360.dp)) { SemestersPanel(emptyList(), onNew = {}, onRename = {}, onRemove = {}) } } }
        onNodeWithText("Nenhum semestre cadastrado ainda.").assertLeftPositionInRootIsEqualTo(16.dp)
    }
}
