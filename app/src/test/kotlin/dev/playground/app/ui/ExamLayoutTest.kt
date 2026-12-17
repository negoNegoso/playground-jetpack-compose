package dev.playground.app.ui

import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.app.classroom.ClassroomUiState
import dev.playground.app.exam.PasteGuard
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.app.presentation.PlaygroundUiState
import dev.playground.app.ui.components.classroom.ClassroomActions
import dev.playground.app.ui.components.classroom.ClassroomStatus
import dev.playground.classroom.discovery.TeacherEndpoint
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ExamBand
import dev.playground.designsystem.components.ExamBandUiState
import dev.playground.designsystem.components.ExamQuestionTabs
import dev.playground.designsystem.components.QuestionTabUiState
import kotlin.test.Test
import kotlin.test.assertTrue

/** Onde fica o painel "Prova" em cada largura de janela. */
@OptIn(ExperimentalTestApi::class)
class ExamLayoutTest {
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
        override fun onSavePreviewImage() {}
    }

    private val examContent = "Enunciado da prova"
    private val editorEmpty = "Selecione um arquivo na árvore ao lado."
    private val previewEmpty = "Abra um arquivo .kt para ver o preview."

    /** Tela com prova cujo painel tem as abas de [tabs] questões. */
    private fun ComposeUiTest.screenWithTabs(width: Dp, tabs: Int) = setContent {
        AcademicTheme {
            Box(Modifier.size(width, 800.dp)) {
                PlaygroundScreen(
                    state = PlaygroundUiState(),
                    examples = emptyList(),
                    pasteGuard = PasteGuard(),
                    actions = actions,
                    examPanel = {
                        val questions = (1..tabs).map { QuestionTabUiState("Questão $it", "Dissertativa", answered = false) }
                        ExamQuestionTabs(questions, selected = 0, onSelect = {})
                    },
                )
            }
        }
    }

    /** Tela com prova; o painel tem um botão que faz o que "Abrir Login.kt" faz: mostrar o editor. */
    private fun ComposeUiTest.screen(width: Dp, examRunning: () -> Boolean = { true }) = setContent {
        AcademicTheme {
            Box(Modifier.size(width, 800.dp)) {
                PlaygroundScreen(
                    state = PlaygroundUiState(),
                    examples = emptyList(),
                    pasteGuard = PasteGuard(),
                    actions = actions,
                    examPanel = if (examRunning()) {
                        { showEditor ->
                            Text(examContent)
                            dev.playground.designsystem.components.PrimaryButton(onClick = showEditor) { Text("Abrir Login.kt") }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }

    @Test
    fun `em 360 a prova vira abas Prova Editor e Preview`() = runComposeUiTest {
        screen(360.dp)
        onNodeWithText("Prova").assertIsDisplayed()
        onNodeWithText("Editor").assertIsDisplayed()
        onNodeWithText("Preview").assertIsDisplayed()
        onNodeWithText(examContent).assertIsDisplayed()
        onAllNodesWithText(editorEmpty).assertCountEquals(0)

        onNodeWithText("Editor").performClick()
        onNodeWithText(editorEmpty).assertIsDisplayed()
        onAllNodesWithText(examContent).assertCountEquals(0)

        onNodeWithText("Preview").performClick()
        onNodeWithText(previewEmpty).assertIsDisplayed()

        onNodeWithText("Prova").performClick()
        onNodeWithText("Abrir Login.kt").performClick()
        onNodeWithText(editorEmpty).assertIsDisplayed()
    }

    @Test
    fun `em 360 a faixa da prova no rodape nao engole os paineis`() = footerFits(360)

    @Test
    fun `em 720 a faixa da prova no rodape nao fica espremida`() = footerFits(720)

    /** Rodapé com aula e faixa da prova em [width] dp: nada quebra uma letra por linha e os painéis seguem visíveis. */
    private fun footerFits(width: Int) = runDesktopComposeUiTest(width = width, height = 760) {
        // Bug visto no app real: no rodapé estreito a faixa ficava com largura quase zero, crescia uma letra por
        // linha e empurrava os painéis para fora da tela.
        setContent {
            AcademicTheme {
                PlaygroundScreen(
                    state = PlaygroundUiState(),
                    examples = emptyList(),
                    pasteGuard = PasteGuard(),
                    actions = actions,
                    statusBarTrailing = {
                        ClassroomStatus(
                            ClassroomUiState(showMonitoringNotice = true, isConnected = true),
                            object : ClassroomActions {
                                override fun connectTo(address: String): String? = null
                                override fun connectTo(teacher: TeacherEndpoint) {}
                                override fun toggleHand() {}
                            },
                        )
                        ExamBand(
                            ExamBandUiState("PDMII 2026-2", "Faltam 73:28", receiptText = null, refusal = null, canSubmitNow = true),
                            onSubmitNow = {},
                        )
                    },
                    examPanel = { Text(examContent) },
                )
            }
        }
        onNodeWithText(examContent).assertIsDisplayed()
        onNodeWithText("PDMII 2026-2").assertIsDisplayed()
        onNodeWithText("Entregar agora…").assertIsDisplayed()
        val connect = onNodeWithText("Conectar à aula…").fetchSemanticsNode().boundsInRoot
        assertTrue(connect.height < 30f, "o botão de conectar quebrou de linha (altura ${connect.height})")
        // Uma linha só: espremido, "Faltam 73:28" quebrava em duas ou mais.
        val time = onNodeWithText("Faltam 73:28").fetchSemanticsNode().boundsInRoot
        assertTrue(time.height < 30f, "o tempo quebrou de linha (altura ${time.height})")
    }

    @Test
    fun `em 1280 a prova fica ao lado do editor e do preview`() = runComposeUiTest {
        screen(1280.dp)
        onNodeWithText(examContent).assertIsDisplayed()
        onNodeWithText(editorEmpty).assertIsDisplayed()
        onNodeWithText(previewEmpty).assertIsDisplayed()
        onNodeWithContentDescription("Recolher Prova").assertIsDisplayed()
    }

    @Test
    fun `em 1280 as questoes aparecem como abas e nao como seletor`() = runDesktopComposeUiTest(width = 1280, height = 800) {
        // Janela de 1280 de verdade: a padrão do teste (1024) cortaria a tela.
        screenWithTabs(1280.dp, tabs = 3)
        onNodeWithText("Questão 1").assertIsDisplayed()
        onNodeWithText("Questão 2").assertIsDisplayed()
        onNodeWithText("Questão 3").assertIsDisplayed()
        onAllNodesWithText("Questão 1 de 3", substring = true).assertCountEquals(0)
        onNodeWithText(editorEmpty).assertIsDisplayed()
        onNodeWithText(previewEmpty).assertIsDisplayed()
    }

    @Test
    fun `em 720 a prova abre sozinha e abrir o projeto mostra o editor e recolhe a prova`() = runComposeUiTest {
        screen(720.dp)
        onNodeWithText(examContent).assertIsDisplayed()
        onAllNodesWithText(editorEmpty).assertCountEquals(0)
        onNodeWithContentDescription("Mostrar Editor").assertIsDisplayed()

        onNodeWithText("Abrir Login.kt").performClick()
        onNodeWithText(editorEmpty).assertIsDisplayed()
        onAllNodesWithText(examContent).assertCountEquals(0)
        onNodeWithContentDescription("Mostrar Prova").assertIsDisplayed()
    }

    @Test
    fun `sem prova nao ha painel Prova e fim da prova volta ao layout normal`() = runComposeUiTest {
        var running by mutableStateOf(true)
        screen(360.dp) { running }
        onNodeWithText(examContent).assertIsDisplayed()

        running = false
        waitForIdle()
        onAllNodesWithText(examContent).assertCountEquals(0)
        onAllNodesWithText("Prova").assertCountEquals(0)
        onNodeWithText(editorEmpty).assertIsDisplayed()
    }
}
