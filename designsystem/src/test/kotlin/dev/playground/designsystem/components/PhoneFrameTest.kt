package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicPhoneFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PhoneFrameTest {
    private fun ComposeUiTest.frame(time: String = "09:41") = setContent {
        PhoneFrame(time = time, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().testTag(CONTENT))
        }
    }

    private fun ComposeUiTest.content(): DpRect = onNodeWithTag(CONTENT, useUnmergedTree = true).getBoundsInRoot()

    private fun assertClose(expected: Dp, actual: Dp) =
        assertTrue((expected - actual).value in -0.5f..0.5f, "esperado $expected, veio $actual")

    @Test
    fun `mostra a hora na barra de status`() = runDesktopComposeUiTest(width = 600, height = 800) {
        frame("09:41")
        onNodeWithText("09:41").assertIsDisplayed()
    }

    @Test
    fun `em largura normal a tela fica dentro da borda`() = runDesktopComposeUiTest(width = 600, height = 800) {
        frame()
        val c = content()
        assertClose(600.dp - AcademicPhoneFrame.bezel * 2, c.right - c.left)
        assertClose(AcademicPhoneFrame.bezel + AcademicPhoneFrame.statusBarHeight, c.top)
        assertClose(800.dp - AcademicPhoneFrame.bezel, c.bottom)
    }

    @Test
    fun `em largura compacta a borda afina`() = runDesktopComposeUiTest(width = 300, height = 600) {
        frame()
        val c = content()
        assertClose(300.dp - AcademicPhoneFrame.bezelCompact * 2, c.right - c.left)
        assertClose(AcademicPhoneFrame.bezelCompact + AcademicPhoneFrame.statusBarHeightCompact, c.top)
    }

    @Test
    fun `altura minima nao quebra`() = runDesktopComposeUiTest(width = 300, height = 20) {
        frame()
        waitForIdle()
        val c = content()
        assertTrue(c.bottom - c.top >= 0.dp)
    }

    @Test
    fun `a tela tem tag propria para medir a area do app`() = runDesktopComposeUiTest(width = 600, height = 800) {
        frame()
        val screen = onNodeWithTag(PhoneFrameTags.SCREEN, useUnmergedTree = true).getBoundsInRoot()
        assertEquals(content(), screen)
    }

    @Test
    fun `camera aparece em moldura normal`() = runDesktopComposeUiTest(width = 300, height = 600) {
        frame()
        onNodeWithTag(PhoneFrameTags.CAMERA, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `camera some em moldura estreitissima para nao encostar na hora`() = runDesktopComposeUiTest(width = 120, height = 400) {
        frame()
        onNodeWithTag(PhoneFrameTags.CAMERA, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("09:41").assertIsDisplayed()
    }

    private companion object {
        const val CONTENT = "conteudo"
    }
}
