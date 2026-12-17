package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import kotlin.test.Test
import kotlin.test.assertTrue

/** Partes da tela da prova que o aluno e a prévia do professor dividem: faixa e corpo da questão. */
@OptIn(ExperimentalTestApi::class)
class ExamScreenPartsTest {
    private val band = ExamBandUiState("Prova 1", "Faltam 60:00", receiptText = null, refusal = null, canSubmitNow = true)

    private fun ComposeUiTest.inBox(width: Dp, height: Dp = 600.dp, content: @androidx.compose.runtime.Composable () -> Unit) = setContent {
        AcademicTheme { Box(Modifier.width(width).height(height)) { content() } }
    }

    @Test
    fun `em 360 a faixa mostra titulo tempo e o botao embaixo`() = runComposeUiTest {
        inBox(360.dp) { ExamBand(band, onSubmitNow = {}) }
        onNodeWithText("Prova 1").assertIsDisplayed()
        onNodeWithText("Faltam 60:00").assertIsDisplayed()
        val time = onNodeWithText("Faltam 60:00").getUnclippedBoundsInRoot()
        val button = onNodeWithText("Entregar agora…").getUnclippedBoundsInRoot()
        assertTrue(button.top >= time.bottom, "botão $button abaixo do tempo $time")
    }

    @Test
    fun `em 1280 a faixa sem entrega nao mostra o botao`() = runComposeUiTest {
        inBox(1280.dp) { ExamBand(band.copy(canSubmitNow = false), onSubmitNow = {}) }
        onNodeWithText("Faltam 60:00").assertIsDisplayed()
        onAllNodesWithText("Entregar agora…").assertCountEquals(0)
    }

    @Test
    fun `em 360 a faixa mostra o aviso da entrega`() = runComposeUiTest {
        val warning = "A questão 3 é grande demais para a entrega: só parte dela foi enviada."
        inBox(360.dp) { ExamBand(band.copy(warning = warning), onSubmitNow = {}) }
        onNodeWithText(warning).assertIsDisplayed()
    }

    @Test
    fun `dissertativa poe a resposta embaixo do enunciado e ate o pe`() = runComposeUiTest {
        inBox(360.dp) {
            EssayQuestionBody("Explique o estado.", StatementImageUiState.None, onOpenImage = {}) {
                EssayAnswerField(
                    "", {}, savedText = null, counterText = "0 de 20 000 caracteres", enabled = false, Modifier.weight(1f), fillHeight = true,
                )
            }
        }
        val statement = onNodeWithText("Explique o estado.").getUnclippedBoundsInRoot()
        val counter = onNodeWithText("0 de 20 000 caracteres").getUnclippedBoundsInRoot()
        assertTrue(counter.top > statement.bottom, "contador $counter abaixo do enunciado $statement")
        // A caixa estica: o contador fica no pé dos 600 dp, não logo abaixo do enunciado.
        assertTrue(counter.bottom > 500.dp, "contador no pé: $counter")
    }

    @Test
    fun `pratica mostra o enunciado e o conteudo do projeto abaixo`() = runComposeUiTest {
        inBox(1280.dp) {
            PracticalQuestionBody("Programe a tela.", StatementImageUiState.Failed, onOpenImage = {}) { Text("Abrir Main.kt") }
        }
        onNodeWithText("Programe a tela.").assertIsDisplayed()
        onNodeWithText(STATEMENT_IMAGE_FAILED).assertIsDisplayed()
        onNodeWithText("Abrir Main.kt").assertIsDisplayed()
    }
}
