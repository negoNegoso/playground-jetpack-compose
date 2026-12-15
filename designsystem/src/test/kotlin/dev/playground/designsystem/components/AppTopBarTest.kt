package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AppTopBarTest {
    private var seen: WindowWidthClass? = null
    private var chosen: String? = null

    private fun ComposeUiTest.bar(width: Dp) = setContent {
        AcademicTheme {
            Box(Modifier.width(width)) {
                AppTopBar(
                    appName = "Compose Playground",
                    overflow = { if (it == WindowWidthClass.Expanded) emptyList() else listOf(MenuOption("Exportar tudo") { chosen = "tudo" }) },
                    secondRow = { Text("Segunda linha") },
                    content = { seen = it; Text("Conteúdo") },
                    actions = { Text("Ação") },
                )
            }
        }
    }

    @Test
    fun `janela grande mostra nome conteudo e acoes sem menu`() = runComposeUiTest {
        bar(1280.dp)
        onNodeWithText("Compose Playground").assertIsDisplayed()
        onNodeWithText("Conteúdo").assertIsDisplayed()
        onNodeWithText("Ação").assertIsDisplayed()
        onAllNodesWithContentDescription(OVERFLOW_DESCRIPTION).assertCountEquals(0)
        onAllNodesWithText("Segunda linha").assertCountEquals(0)
        assertEquals(WindowWidthClass.Expanded, seen)
    }

    @Test
    fun `janela media mostra o menu com as opcoes`() = runComposeUiTest {
        bar(720.dp)
        assertEquals(WindowWidthClass.Medium, seen)
        onNodeWithContentDescription(OVERFLOW_DESCRIPTION).performClick()
        onNodeWithText("Exportar tudo").performClick()
        assertEquals("tudo", chosen)
    }

    @Test
    fun `janela pequena esconde o nome e mostra a segunda linha`() = runComposeUiTest {
        bar(360.dp)
        assertEquals(WindowWidthClass.Compact, seen)
        onNodeWithText("{ }").assertIsDisplayed()
        onAllNodesWithText("Compose Playground").assertCountEquals(0)
        onNodeWithText("Segunda linha").assertIsDisplayed()
        onNodeWithContentDescription(OVERFLOW_DESCRIPTION).assertIsDisplayed()
    }

    @Test
    fun `botao de menu abre as opcoes com descricao`() = runComposeUiTest {
        var picked: String? = null
        setContent {
            AcademicTheme {
                MenuButton("Exemplos", listOf(MenuOption("Contador", "Estado com clique") { picked = "contador" }), style = MenuButtonStyle.Primary)
            }
        }
        onNodeWithText("Exemplos  ▾").performClick()
        onNodeWithText("Estado com clique").assertIsDisplayed()
        onNodeWithText("Contador").performClick()
        assertEquals("contador", picked)
    }
}
