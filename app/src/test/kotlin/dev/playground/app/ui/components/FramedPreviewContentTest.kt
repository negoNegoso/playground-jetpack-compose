package dev.playground.app.ui.components

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.playground.designsystem.components.PhoneFrameTags
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class FramedPreviewContentTest {
    /** App de aluno de teste: um contador com botão. */
    @androidx.compose.runtime.Composable
    private fun Counter() {
        var count by remember { mutableIntStateOf(0) }
        Button(onClick = { count++ }) { Text("Somar") }
        Text("Contador: $count")
    }

    @Test
    fun `clique chega ao conteudo do aluno`() = runDesktopComposeUiTest(width = 600, height = 800) {
        setContent { FramedPreviewContent(Color.White, rememberGraphicsLayer(), "09:41") { Counter() } }

        onNodeWithText("Somar").performClick()
        onNodeWithText("Contador: 1").assertIsDisplayed()
    }

    @Test
    fun `a camada de captura tem o tamanho da tela e nao do painel`() = runDesktopComposeUiTest(width = 600, height = 800) {
        var layer: GraphicsLayer? = null
        setContent {
            val l = rememberGraphicsLayer().also { layer = it }
            FramedPreviewContent(Color.White, l, "09:41") { Counter() }
        }
        waitForIdle()

        val screen = onNodeWithTag(PhoneFrameTags.SCREEN, useUnmergedTree = true).fetchSemanticsNode().size
        val captured = checkNotNull(layer).size
        assertTrue(captured.width < 600 * density.density, "a foto não pode ter a largura do painel inteiro")
        assertEquals(screen.width, captured.width)
        assertEquals(screen.height, captured.height)
    }

    @Test
    fun `trocar a hora nao reseta o estado do aluno`() = runDesktopComposeUiTest(width = 600, height = 800) {
        var time by mutableStateOf("09:41")
        setContent { FramedPreviewContent(Color.White, rememberGraphicsLayer(), time) { Counter() } }

        onNodeWithText("Somar").performClick()
        time = "09:42"
        onNodeWithText("09:42").assertIsDisplayed()
        onNodeWithText("Contador: 1").assertIsDisplayed()
    }
}
