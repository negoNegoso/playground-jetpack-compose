package dev.playground.designsystem.components

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class BrandMarkTest {
    @Test
    fun `mostra a marca e o nome do app`() = runComposeUiTest {
        setContent { AcademicTheme { BrandMark(appName = "Playground Professor") } }
        onNodeWithText("{ }").assertIsDisplayed()
        onNodeWithText("Playground Professor").assertIsDisplayed()
    }

    @Test
    fun `janela estreita mostra so o quadrado`() = runComposeUiTest {
        setContent { AcademicTheme { BrandMark(appName = null) } }
        onNodeWithText("{ }").assertIsDisplayed()
        onAllNodesWithText("Playground", substring = true).assertCountEquals(0)
    }
}
