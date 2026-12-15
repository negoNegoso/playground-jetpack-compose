package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.ui.components.ApplyExamDialog
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ApplyExamDialogTest {
    private val semesters = listOf(Semester("s1", "2026/2"), Semester("s2", "2027/1"))

    @Test
    fun janelaPequenaAplicaParaOSemestreEscolhido() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme { Box(Modifier.width(360.dp)) { ApplyExamDialog("Prova 1", semesters, onApply = { target = it }, onDismiss = {}) } }
        }
        onNodeWithText("Semestre 2027/1").performClick()
        assertEquals(ExamTarget.Semester("s2"), target)
    }

    @Test
    fun janelaGrandeAplicaParaTodosOsLivres() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme { Box(Modifier.width(1280.dp)) { ApplyExamDialog("Prova 1", semesters, onApply = { target = it }, onDismiss = {}) } }
        }
        onNodeWithText("Todos os alunos livres").performClick()
        assertEquals(ExamTarget.AllFree, target)
    }
}
