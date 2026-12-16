package dev.playground.app.ui.components.exam

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.app.exam.PasteGuard
import dev.playground.app.presentation.EssayUiState
import dev.playground.app.presentation.ExamPanelUiState
import dev.playground.app.presentation.ProjectUiState
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.QuestionTabUiState
import dev.playground.designsystem.components.STATEMENT_IMAGE_FAILED
import dev.playground.designsystem.components.StatementImageUiState
import java.awt.datatransfer.StringSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ExamPanelTest {
    private val events = mutableListOf<String>()

    private val actions = object : ExamPanelActions {
        override fun select(index: Int) { events += "aba:$index" }
        override fun typeAnswer(text: String) { events += "texto:$text" }
        override fun openProject(index: Int) { events += "projeto:$index" }
        override fun openImage(index: Int) { events += "imagem:$index" }
        override fun closeImage() { events += "fechar-imagem" }
        override fun onPasteBlocked() { events += "cola-bloqueada" }
    }

    /** Clipboard do sistema, que qualquer outro app (navegador, ChatGPT) pode preencher. */
    private class SystemClipboard(var entry: ClipEntry? = null) : Clipboard {
        override suspend fun getClipEntry() = entry
        override suspend fun setClipEntry(clipEntry: ClipEntry?) { entry = clipEntry }
    }

    private val tabs = listOf(
        QuestionTabUiState("Questão 1", "Dissertativa", answered = false),
        QuestionTabUiState("Questão 2", "Prática", answered = false),
    )

    private val essay = ExamPanelUiState(
        tabs = tabs,
        selected = 0,
        statement = "Explique o estado.",
        image = StatementImageUiState.None,
        essay = EssayUiState("", savedText = null, counterText = "0 de 20 000 caracteres", enabled = true),
        project = null,
    )

    private val practical = essay.copy(
        selected = 1,
        statement = "Arrume o login.",
        essay = null,
        project = ProjectUiState("prova-1-questao-2", "prova-1-questao-2/Login.kt", "Abrir Login.kt"),
    )

    private fun ComposeUiTest.panel(
        state: ExamPanelUiState,
        width: Dp = 1280.dp,
        guard: PasteGuard = PasteGuard(),
        clipboard: Clipboard = SystemClipboard(),
    ) = setContent {
        AcademicTheme {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                Box(Modifier.width(width).height(800.dp)) { ExamPanel(state, guard, actions) }
            }
        }
    }

    private fun stateIs(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun `em 1280 mostra abas enunciado e a caixa de resposta`() = runComposeUiTest {
        panel(essay, 1280.dp)
        onNodeWithText("Questão 2").assertIsDisplayed()
        onNodeWithText("Explique o estado.").assertIsDisplayed()
        onNodeWithText("Sua resposta").assertIsDisplayed()
        onNodeWithText("0 de 20 000 caracteres").assertIsDisplayed()
        onNodeWithText("Questão 2").performClick()
        assertEquals(listOf("aba:1"), events)
    }

    @Test
    fun `em 360 as questoes viram seletor e a caixa aparece`() = runComposeUiTest {
        panel(essay, 360.dp)
        onNodeWithText("Questão 1 de 2 · Dissertativa", substring = true).assertIsDisplayed()
        onNodeWithText("Explique o estado.").assertIsDisplayed()
        onNodeWithText("Sua resposta").assertIsDisplayed()
    }

    @Test
    fun `colar texto de fora na caixa e bloqueado`() = runComposeUiTest {
        panel(essay, 360.dp, clipboard = SystemClipboard(ClipEntry(StringSelection("resposta do ChatGPT"))))
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.PasteText)
        waitUntil(timeoutMillis = 2_000) { events.isNotEmpty() }

        assertTrue(events.none { it.startsWith("texto:") }, events.toString())
        assertTrue("cola-bloqueada" in events, events.toString())
    }

    @Test
    fun `colar o que foi copiado dentro do app continua valendo`() = runComposeUiTest {
        val guard = PasteGuard().apply { recordInternalCopy("val contador = 0") }
        panel(essay, 1280.dp, guard = guard, clipboard = SystemClipboard(ClipEntry(StringSelection("val contador = 0"))))
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.PasteText)
        waitUntil(timeoutMillis = 2_000) { events.isNotEmpty() }

        assertTrue("texto:val contador = 0" in events, events.toString())
    }

    @Test
    fun `digitar chama typeAnswer`() = runComposeUiTest {
        panel(essay, 1280.dp)
        onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { it(androidx.compose.ui.text.AnnotatedString("Oi")) }
        assertEquals(listOf("texto:Oi"), events)
    }

    @Test
    fun `prova encerrada desabilita a caixa`() = runComposeUiTest {
        panel(essay.copy(essay = essay.essay!!.copy(text = "Resposta", enabled = false)), 360.dp)
        onNodeWithText("Resposta").assertIsNotEnabled()
    }

    @Test
    fun `aba respondida aparece como respondida`() = runComposeUiTest {
        panel(essay.copy(tabs = listOf(tabs[0].copy(answered = true), tabs[1])), 1280.dp)
        onNodeWithContentDescription("Questão 1 · Dissertativa", substring = true).assert(stateIs("respondida"))
    }

    @Test
    fun `pratica mostra o botao que abre o projeto`() = runComposeUiTest {
        panel(practical, 360.dp)
        onNodeWithText("Arrume o login.").assertIsDisplayed()
        onNodeWithText("Abrir Login.kt").performClick()
        assertEquals(listOf("projeto:1"), events)
    }

    @Test
    fun `imagem que falhou mostra o aviso em 360 e 1280`() {
        listOf(360.dp, 1280.dp).forEach { width ->
            runComposeUiTest {
                panel(essay.copy(image = StatementImageUiState.Failed), width)
                onNodeWithText(STATEMENT_IMAGE_FAILED).assertIsDisplayed()
                onNodeWithText("Sua resposta").assertIsDisplayed()
            }
        }
    }

    @Test
    fun `gravacao recusada mostra um aviso curto`() = runComposeUiTest {
        val error = "A resposta não foi salva (disco cheio). Avise o professor."
        panel(essay.copy(essay = essay.essay!!.copy(saveError = error)), 360.dp)
        onNodeWithText(error).assertIsDisplayed()
    }
}
