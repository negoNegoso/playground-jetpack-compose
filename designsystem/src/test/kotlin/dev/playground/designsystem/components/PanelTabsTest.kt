package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PanelTabsTest {
    private val labels = listOf("Prova", "Editor", "Preview")

    @Test
    fun `em 360 mostra as tres abas e marca a escolhida`() = runComposeUiTest {
        val chosen = mutableListOf<Int>()
        setContent { AcademicTheme { Box(Modifier.width(360.dp)) { PanelTabs(labels, selected = 0, onSelect = { chosen += it }) } } }

        labels.forEach { onNodeWithText(it).assertIsDisplayed() }
        onNodeWithText("Prova").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        onNodeWithText("Editor").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
        onNodeWithText("Preview").performClick()
        assertEquals(listOf(2), chosen)
    }

    @Test
    fun `em 1280 as abas continuam visiveis`() = runComposeUiTest {
        setContent { AcademicTheme { Box(Modifier.width(1280.dp)) { PanelTabs(labels, selected = 1, onSelect = {}) } } }
        labels.forEach { onNodeWithText(it).assertIsDisplayed() }
        onNodeWithText("Editor").assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
    }
}
