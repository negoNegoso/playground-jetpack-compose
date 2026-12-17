package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ExamSwitcherTest {
    private val state = ExamSwitcherUiState(
        exams = listOf(
            ExamTabUiState("a", "LDDM 2026-2", "42:17"),
            ExamTabUiState("b", "PDMII 2026-2", "1:12:05", isNew = true),
            ExamTabUiState("c", "Recuperação", "Sem horário"),
        ),
        selectedId = "a",
    )

    @Test
    fun `em 1280 mostra titulo e tempo de cada prova e marca a escolhida`() = runComposeUiTest {
        val chosen = mutableListOf<String>()
        setContent { AcademicTheme { Box(Modifier.width(1280.dp)) { ExamSwitcher(state, onSelect = { chosen += it }) } } }

        listOf("LDDM 2026-2", "42:17", "PDMII 2026-2", "1:12:05", "Recuperação", "Sem horário").forEach {
            onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
        onNodeWithText("LDDM 2026-2").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        onNodeWithText("PDMII 2026-2").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
        onNodeWithText("PDMII 2026-2").performClick()
        assertEquals(listOf("b"), chosen)
    }

    @Test
    fun `ponto de nova so na prova que chegou e nao foi aberta`() = runComposeUiTest {
        setContent { AcademicTheme { Box(Modifier.width(1280.dp)) { ExamSwitcher(state, onSelect = {}) } } }
        assertEquals(1, onAllNodesWithContentDescription("nova", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `em 360 as abas ficam numa linha so e rolam de lado`() = runComposeUiTest {
        setContent {
            AcademicTheme { Box(Modifier.width(360.dp).testTag("caixa")) { ExamSwitcher(state, onSelect = {}, Modifier.testTag("seletor")) } }
        }
        val height = onNodeWithTag("seletor").getUnclippedBoundsInRoot().let { it.bottom - it.top }
        // Uma linha: aba (36 dp) + 8 dp em cima e embaixo. Se quebrasse, passaria de 52 dp.
        assertTrue(height <= 56.dp, "seletor com $height em 360 dp")
        onNodeWithText("LDDM 2026-2").assertIsDisplayed()
    }
}
