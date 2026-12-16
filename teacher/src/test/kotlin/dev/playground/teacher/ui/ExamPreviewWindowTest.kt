package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.QUESTION_SELECTOR_DESCRIPTION
import dev.playground.designsystem.components.QuestionTabUiState
import dev.playground.designsystem.components.StatementImageUiState
import dev.playground.teacher.presentation.CheckItem
import dev.playground.teacher.presentation.ExamPreviewUiState
import dev.playground.teacher.presentation.PreviewQuestionUiState
import dev.playground.teacher.ui.components.ExamPreviewContent
import kotlin.test.Test
import kotlin.test.assertEquals

/** Conteúdo da janela "Prévia da prova · como o aluno vê" (a janela nativa não abre no CI, que não tem tela). */
@OptIn(ExperimentalTestApi::class)
class ExamPreviewWindowTest {
    private val state = ExamPreviewUiState(
        templateId = "t1",
        title = "Prova 1 · Estados",
        timeText = "Faltam 60:00 · tempo parado",
        questions = listOf(
            PreviewQuestionUiState(
                QuestionTabUiState("Questão 1", "Dissertativa", answered = false),
                "Explique o estado da tela.",
                StatementImageUiState.None,
                isEssay = true,
                projectFiles = emptyList(),
            ),
            PreviewQuestionUiState(
                QuestionTabUiState("Questão 2", "Prática", answered = false),
                "Programe a tela de login.",
                StatementImageUiState.Failed,
                isEssay = false,
                projectFiles = listOf("Leia.md", "src/Main.kt"),
            ),
        ),
        checks = listOf(
            CheckItem(true, "1 dissertativa e 1 prática"),
            CheckItem(false, "A imagem da questão 2 não abre"),
            CheckItem(true, "Tamanho: 1 mil de 300 mil caracteres"),
        ),
    )

    private val events = mutableListOf<String>()

    private fun ComposeUiTest.preview() = setContent {
        AcademicTheme {
            Box(Modifier.fillMaxSize()) {
                ExamPreviewContent(
                    state,
                    onClose = { events += "fechar" },
                    onEdit = { events += "editar" },
                    onOpenImage = { events += "imagem $it" },
                )
            }
        }
    }

    @Test
    fun `em 360 mostra o seletor de questao a faixa com tempo parado e a caixa desabilitada`() = runDesktopComposeUiTest(360, 800) {
        preview()
        onNodeWithContentDescription(QUESTION_SELECTOR_DESCRIPTION).assertIsDisplayed()
        onAllNodesWithText("Questão 1 de 2", substring = true).assertCountEquals(1)
        onNodeWithText("Prova 1 · Estados").assertIsDisplayed()
        onNodeWithText("Faltam 60:00 · tempo parado").assertIsDisplayed()
        onNodeWithText("Explique o estado da tela.").assertIsDisplayed()
        // Caixa desabilitada: existe (texto editável), mas sem a ação de digitar.
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)).assertIsNotEnabled()
        onAllNodes(hasSetTextAction()).assertCountEquals(0)
        onNodeWithText("0 de 20 000 caracteres").assertIsDisplayed()
        // A prévia não entrega nada: sem "Entregar agora".
        onAllNodesWithText("Entregar agora").assertCountEquals(0)
    }

    @Test
    fun `em 360 voltar e editar chama onEdit e esta correta chama onClose`() = runDesktopComposeUiTest(360, 800) {
        preview()
        onNodeWithText("Voltar e editar").assertIsDisplayed().performClick()
        onNodeWithText("Está correta").assertIsDisplayed().performClick()
        assertEquals(listOf("editar", "fechar"), events)
    }

    @Test
    fun `em 360 a conferencia fica na aba dela`() = runDesktopComposeUiTest(360, 800) {
        preview()
        onAllNodesWithText("A imagem da questão 2 não abre").assertCountEquals(0)
        onNodeWithText("Conferência").performClick()
        onNodeWithText("1 dissertativa e 1 prática").assertIsDisplayed()
        onNodeWithText("A imagem da questão 2 não abre").assertIsDisplayed()
        onNodeWithText("Tamanho: 1 mil de 300 mil caracteres").assertIsDisplayed()
    }

    @Test
    fun `em 1280 mostra abas das questoes e a conferencia ao lado`() = runDesktopComposeUiTest(1280, 800) {
        preview()
        onNodeWithText("Questão 1").assertIsDisplayed()
        onNodeWithText("Questão 2").assertIsDisplayed()
        onAllNodesWithContentDescription(QUESTION_SELECTOR_DESCRIPTION).assertCountEquals(0)
        onNodeWithText("Conferência").assertIsDisplayed()
        onNodeWithText("1 dissertativa e 1 prática").assertIsDisplayed()
        onNodeWithText("A imagem da questão 2 não abre").assertIsDisplayed()
        onNodeWithText("Faltam 60:00 · tempo parado").assertIsDisplayed()
        onNodeWithText("Voltar e editar").performClick()
        assertEquals(listOf("editar"), events)
    }

    @Test
    fun `em 1280 escolher 360 simula a janela estreita do aluno`() = runDesktopComposeUiTest(1280, 800) {
        preview()
        onAllNodesWithContentDescription(QUESTION_SELECTOR_DESCRIPTION).assertCountEquals(0)
        onNodeWithText("360 dp").performClick()
        onNodeWithContentDescription(QUESTION_SELECTOR_DESCRIPTION).assertIsDisplayed()
        onNodeWithText("1280 dp").performClick()
        onAllNodesWithContentDescription(QUESTION_SELECTOR_DESCRIPTION).assertCountEquals(0)
    }

    @Test
    fun `pratica mostra o aviso da imagem e ver arquivos lista o projeto`() = runDesktopComposeUiTest(1280, 800) {
        preview()
        onNodeWithText("Questão 2").performClick()
        onNodeWithText("Programe a tela de login.").assertIsDisplayed()
        onNodeWithText("A imagem não chegou. Avise o professor.").assertIsDisplayed()
        onAllNodesWithText("src/Main.kt").assertCountEquals(0)
        onNodeWithText("Ver arquivos").performClick()
        onNodeWithText("Leia.md").assertIsDisplayed()
        onNodeWithText("src/Main.kt").assertIsDisplayed()
    }
}
