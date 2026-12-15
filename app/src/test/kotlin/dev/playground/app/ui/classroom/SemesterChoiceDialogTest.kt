package dev.playground.app.ui.classroom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.app.ui.components.classroom.SemesterChoiceDialog
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SemesterChoiceDialogTest {
    private val options = (1..20).map { SemesterOption("s$it", "Semestre $it") }

    @Test
    fun janelaPequenaRolaAteOUltimoSemestre() = runComposeUiTest {
        var chosen: String? = null
        setContent { AcademicTheme { Box(Modifier.size(360.dp, 320.dp)) { SemesterChoiceDialog(options) { chosen = it } } } }
        onNodeWithText("Semestre 20").performScrollTo().performClick()
        assertEquals("s20", chosen)
    }

    @Test
    fun janelaGrandeEscolheSemSemestreEmAgoraNao() = runComposeUiTest {
        var chosen: String? = "x"
        setContent { AcademicTheme { Box(Modifier.size(1280.dp, 800.dp)) { SemesterChoiceDialog(options.take(2)) { chosen = it } } } }
        onNodeWithText("Agora não").performClick()
        assertEquals(null, chosen)
    }
}
