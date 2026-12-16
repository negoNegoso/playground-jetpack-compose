package dev.playground.designsystem.components

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PanelActionButtonTest {
    private val label = "Salvar como imagem"
    private val hint = "Rode o código para ter um preview."

    @Test
    fun `em 1280 mostra o rotulo e responde ao clique`() = runDesktopComposeUiTest(width = 1280, height = 200) {
        var clicks = 0
        setContent { AcademicTheme { PanelActionButton(label, glyph = "↓", onClick = { clicks++ }) } }

        onNodeWithText(label).assertIsDisplayed().assertIsEnabled().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `em 360 compacto vira so o icone com a descricao do rotulo`() = runDesktopComposeUiTest(width = 360, height = 200) {
        var clicks = 0
        setContent { AcademicTheme { PanelActionButton(label, glyph = "↓", onClick = { clicks++ }, compact = true) } }

        onAllNodesWithText(label).assertCountEquals(0)
        onNodeWithContentDescription(label).assertIsDisplayed().performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `desativado mostra a dica ao passar o mouse`() = runDesktopComposeUiTest(width = 360, height = 200) {
        var clicks = 0
        setContent { AcademicTheme { PanelActionButton(label, glyph = "↓", onClick = { clicks++ }, enabled = false, hint = hint) } }

        onNodeWithText(label).assertIsNotEnabled().performClick()
        assertEquals(0, clicks)
        onNodeWithText(label).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        onNodeWithText(hint).assertIsDisplayed()
    }
}
