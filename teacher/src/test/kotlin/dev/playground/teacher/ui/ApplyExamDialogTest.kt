package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.presentation.ExamComputerChoice
import dev.playground.teacher.ui.components.ApplyExamDialog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ApplyExamDialogTest {
    private val semesters = listOf(Semester("s1", "2026/2"), Semester("s2", "2027/1"))
    private val computers = listOf(
        ExamComputerChoice("PC01", "PC01", "Semestre 2026/2"),
        ExamComputerChoice("PC02", "PC02", "Sem semestre"),
        ExamComputerChoice("PC03", "PC03", "Sem semestre · também em: LDDM"),
    )

    @Test
    fun janelaPequenaAplicaParaOSemestreEscolhido() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) { ApplyExamDialog("Prova 1", semesters, computers, onApply = { target = it }, onDismiss = {}) }
            }
        }
        onNodeWithText("Semestre 2027/1").performClick()
        assertEquals(ExamTarget.Semester("s2"), target)
    }

    @Test
    fun janelaGrandeAplicaParaTodosOsConectados() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) { ApplyExamDialog("Prova 1", semesters, computers, onApply = { target = it }, onDismiss = {}) }
            }
        }
        onNodeWithText("Todos os conectados").performClick()
        assertEquals(ExamTarget.AllFree, target)
    }

    @Test
    fun janelaPequenaAplicaParaOsComputadoresMarcados() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) { ApplyExamDialog("Prova 1", semesters, computers, onApply = { target = it }, onDismiss = {}) }
            }
        }
        onNodeWithText("Escolher computadores", substring = true).performClick()
        onNodeWithText("Aplicar para 0").assertIsNotEnabled()
        onNodeWithText("PC01").performClick()
        onNodeWithText("PC02").performClick()
        onNodeWithText("PC02").performClick()
        onNodeWithText("Aplicar para 1").assertIsEnabled().performClick()
        assertEquals(ExamTarget.Computers(setOf("PC01")), target)
    }

    @Test
    fun janelaGrandeDeixaMarcarQuemJaEstaEmOutraProva() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(1280.dp)) { ApplyExamDialog("Prova 2", semesters, computers, onApply = { target = it }, onDismiss = {}) }
            }
        }
        onNodeWithText("Escolher computadores", substring = true).performClick()
        onNodeWithText("Sem semestre · também em: LDDM").assertExists()
        onNodeWithText("PC03").performClick()
        onNodeWithText("Aplicar para 1").assertIsEnabled().performClick()
        assertEquals(ExamTarget.Computers(setOf("PC03")), target)
    }

    @Test
    fun voltarDaListaMostraOsAlvos() = runComposeUiTest {
        var target: ExamTarget? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) { ApplyExamDialog("Prova 1", semesters, computers, onApply = { target = it }, onDismiss = {}) }
            }
        }
        onNodeWithText("Escolher computadores", substring = true).performClick()
        onNodeWithText("Voltar").performClick()
        onNodeWithText("Todos os conectados").assertExists()
        assertNull(target)
    }

    @Test
    fun semComputadoresConectadosNaoOfereceEscolher() = runComposeUiTest {
        setContent {
            AcademicTheme { Box(Modifier.width(360.dp)) { ApplyExamDialog("Prova 1", semesters, emptyList(), onApply = {}, onDismiss = {}) } }
        }
        onNodeWithText("Escolher computadores", substring = true).assertDoesNotExist()
    }

    @Test
    fun janelaPequenaAvisaQuandoTodosSaemDuranteAEscolha() = runComposeUiTest {
        var lista by mutableStateOf(computers)
        setContent {
            AcademicTheme { Box(Modifier.width(360.dp)) { ApplyExamDialog("Prova 1", semesters, lista, onApply = {}, onDismiss = {}) } }
        }
        onNodeWithText("Escolher computadores", substring = true).performClick()
        lista = emptyList()
        onNodeWithText("Nenhum computador conectado.").assertExists()
    }
}
