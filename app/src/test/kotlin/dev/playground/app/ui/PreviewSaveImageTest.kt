package dev.playground.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.playground.app.exam.PasteGuard
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.presentation.PreviewState
import dev.playground.app.ui.components.PreviewHeaderActions
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** Botão "Salvar como imagem" na barra do painel Preview, em 360 e 1280 dp. */
@OptIn(ExperimentalTestApi::class)
class PreviewSaveImageTest {
    private val label = "Salvar como imagem"
    private val hint = "Rode o código para ter um preview."
    private var saves = 0

    private val actions = object : PlaygroundActions {
        override fun onItemClick(path: String) {}
        override fun createFile(name: String): String? = null
        override fun createFolder(name: String): String? = null
        override fun renameSelected(newName: String): String? = null
        override fun deleteSelected() {}
        override fun onExampleSelected(example: Example) {}
        override fun onTabSelected(path: String) {}
        override fun onTabClosed(path: String) {}
        override fun onEditorChange(value: TextFieldValue) {}
        override fun onDiagnosticClick(item: DiagnosticItem) {}
        override fun onPreviewCrashed(error: Throwable) {}
        override fun onExport(target: ExportTarget) {}
        override fun onPasteBlocked() {}
        override fun onOpenLibraries() {}
        override fun onCloseLibraries() {}
        override fun onAddLibrary(id: String) {}
        override fun onRemoveLibrary(id: String) {}
        override fun onSavePreviewImage() { saves++ }
    }

    private fun ComposeUiTest.screen(width: Int, exam: Boolean = false) = setContent {
        AcademicTheme {
            Box(Modifier.size(width.dp, 800.dp)) {
                PlaygroundScreen(
                    state = PlaygroundUiState(),
                    examples = emptyList(),
                    pasteGuard = PasteGuard(),
                    actions = actions,
                    examPanel = if (exam) ({ _ -> Text("Enunciado") }) else null,
                )
            }
        }
    }

    @Test
    fun `em 1280 a barra do Preview mostra o botao com rotulo, desativado sem preview e com a dica`() =
        runDesktopComposeUiTest(width = 1280, height = 800) {
            screen(1280)
            onNodeWithText(label).assertIsDisplayed().assertIsNotEnabled().performClick()
            assertEquals(0, saves)
            onNodeWithText(label).performMouseInput { moveTo(center) }
            mainClock.advanceTimeBy(1_000)
            onNodeWithText(hint).assertIsDisplayed()
        }

    @Test
    fun `em 360 a barra do Preview mostra so o icone`() = runDesktopComposeUiTest(width = 360, height = 800) {
        screen(360)
        onNodeWithContentDescription("Mostrar Preview").performClick()
        onNodeWithContentDescription(label).assertIsDisplayed().assertIsNotEnabled()
        onAllNodesWithText(label).assertCountEquals(0)
        // O botão novo não empurra o de recolher para fora do cabeçalho.
        onNodeWithContentDescription("Recolher Preview").assertIsDisplayed()
    }

    @Test
    fun `em 360 com prova a aba Preview tambem tem o botao`() = runDesktopComposeUiTest(width = 360, height = 800) {
        screen(360, exam = true)
        onNodeWithText("Preview").performClick()
        onNodeWithContentDescription(label).assertIsDisplayed()
    }

    @Test
    fun `com preview pronto o botao fica ativo e salva, em 1280 e em 360`() = runDesktopComposeUiTest(width = 1280, height = 200) {
        var compact by mutableStateOf(false)
        setContent {
            AcademicTheme {
                Row {
                    PreviewHeaderActions(PreviewState.Ready(1) {}, isCompiling = false, compact = compact, onSaveImage = actions::onSavePreviewImage)
                }
            }
        }
        onNodeWithText(label).assertIsEnabled().performClick()
        assertEquals(1, saves)

        compact = true
        waitForIdle()
        onNodeWithContentDescription(label).assertIsEnabled().performClick()
        assertEquals(2, saves)
    }
}
