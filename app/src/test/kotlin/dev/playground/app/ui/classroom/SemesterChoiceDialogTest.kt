package dev.playground.app.ui.classroom

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.app.ui.components.classroom.SemesterChoiceContent
import dev.playground.app.ui.components.classroom.dialogHeight
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** O diálogo é uma janela real; aqui se testa o conteúdo dele nas larguras pequena e grande. */
@OptIn(ExperimentalTestApi::class)
class SemesterChoiceDialogTest {
    private val options = (1..20).map { SemesterOption("s$it", "Semestre $it") }

    @Test
    fun janelaPequenaRolaAteOUltimoSemestre() = runComposeUiTest {
        var chosen: String? = null
        setContent { AcademicTheme { Column(Modifier.size(360.dp, 320.dp)) { SemesterChoiceContent(options) { chosen = it } } } }
        onNodeWithText("Agora não").assertExists()
        onNodeWithText("Semestre 20").performScrollTo().performClick()
        assertEquals("s20", chosen)
    }

    @Test
    fun janelaGrandeEscolheSemSemestreEmAgoraNao() = runComposeUiTest {
        var chosen: String? = "x"
        setContent { AcademicTheme { Column(Modifier.size(1280.dp, 800.dp)) { SemesterChoiceContent(options.take(2)) { chosen = it } } } }
        onNodeWithText("Agora não").performClick()
        assertEquals(null, chosen)
    }

    @Test
    fun alturaDaJanelaCresceComALista_eTemTeto() {
        assertTrue(dialogHeight(2) < dialogHeight(4))
        assertEquals(dialogHeight(20), dialogHeight(50))
    }
}
