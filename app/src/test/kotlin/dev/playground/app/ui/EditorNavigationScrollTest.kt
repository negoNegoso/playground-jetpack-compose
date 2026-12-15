package dev.playground.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.CodeEditor
import dev.playground.designsystem.components.EditorNavigation
import kotlin.test.Test
import kotlin.test.assertTrue

/** A ida à linha precisa rolar de verdade, mesmo marcando a navegação como feita. */
@OptIn(ExperimentalTestApi::class)
class EditorNavigationScrollTest {
    @Test
    fun `clicar num erro rola o editor ate a linha`() = runComposeUiTest {
        val panels = StudioPanelsState(WindowWidthClass.Expanded)
        val text = (1..300).joinToString("\n") { "val linha$it = $it" }
        // Como no app: o ViewModel põe o cursor na linha do erro junto com a navegação.
        val cursor = TextRange(text.indexOf("val linha250 "))
        // Simula o app: o estado muda (digitação, compilação) enquanto o editor ainda rola.
        var unrelated by mutableStateOf(0)
        var navigation by mutableStateOf<EditorNavigation?>(null)
        setContent {
            AcademicTheme {
                Box(Modifier.size(400.dp, 300.dp)) {
                    unrelated.toString()
                    CodeEditor(
                        TextFieldValue(text, cursor),
                        {},
                        panels.pendingNavigation(navigation, activeTab = "A.kt"),
                        onNavigationApplied = panels::markApplied,
                    )
                }
            }
        }
        navigation = EditorNavigation("A.kt", 250, id = 1)
        mainClock.advanceTimeBy(50)
        unrelated++
        mainClock.advanceTimeBy(2_000)
        waitForIdle()
        val scrolled = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        assertTrue(scrolled > 4000f, "a linha 250 deveria estar na tela; o editor rolou $scrolled")
    }
}
