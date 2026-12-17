package dev.playground.app.ui.components.exam

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.QuestionTabUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Confirmação do "Entregar agora…" (canvas: Aluno · Confirmar Entregar agora). */
@OptIn(ExperimentalTestApi::class)
class SubmitExamDialogTest {
    private val tabs = listOf(
        QuestionTabUiState("Questão 1", "Dissertativa", answered = true),
        QuestionTabUiState("Questão 2", "Prática", answered = false),
    )

    @Test
    fun `texto conta as questoes respondidas da prova`() {
        val state = SubmitExamUiState.of("p1", "LDDM 2026-2", tabs)
        assertEquals("p1", state.examId)
        assertEquals("Vamos enviar suas respostas da prova \"LDDM 2026-2\" para o professor.", state.message)
        assertEquals("Respondidas: 1 de 2 questões.", state.answeredText)
    }

    @Test
    fun `sem o painel da prova nao conta as questoes`() {
        assertNull(SubmitExamUiState.of("p1", "LDDM 2026-2", tabs = null).answeredText)
        assertEquals("Respondida: 1 de 1 questão.", SubmitExamUiState.of("p1", "X", tabs.take(1)).answeredText)
    }

    @Test
    fun `botoes cabem na janela mesmo com titulo longo`() = runComposeUiTest {
        // Área útil da janela de 480 x 320 dp: menos a barra do sistema (~30) e o padding (2 x 24).
        setContent {
            AcademicTheme {
                Column(Modifier.size(432.dp, 242.dp)) {
                    SubmitExamContent(
                        SubmitExamUiState.of("p1", "Programação para Dispositivos Móveis II · turma da noite 2026-2", tabs),
                        onConfirm = {},
                        onDismiss = {},
                    )
                }
            }
        }
        onNodeWithText("Entregar").assertIsDisplayed()
        onNodeWithText("Voltar").assertIsDisplayed()
    }

    @Test
    fun `dois cliques em entregar confirmam uma vez`() = runComposeUiTest {
        var confirmed = 0
        setContent {
            AcademicTheme {
                Column(Modifier.width(360.dp)) {
                    SubmitExamContent(SubmitExamUiState.of("p1", "LDDM", tabs), onConfirm = { confirmed++ }, onDismiss = {})
                }
            }
        }
        onNodeWithText("Entregar").performClick()
        onNodeWithText("Entregar").performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun `voltar nao entrega e entregar confirma`() = runComposeUiTest {
        var confirmed = 0
        var dismissed = 0
        setContent {
            AcademicTheme {
                Column(Modifier.width(360.dp)) {
                    SubmitExamContent(
                        SubmitExamUiState.of("p1", "LDDM 2026-2", tabs),
                        onConfirm = { confirmed++ },
                        onDismiss = { dismissed++ },
                    )
                }
            }
        }
        onNodeWithText("Respondidas: 1 de 2 questões.").assertIsDisplayed()
        onNodeWithText("Depois de entregar, a prova fica só para leitura e não dá para entregar de novo.").assertIsDisplayed()
        onNodeWithText("Voltar").performClick()
        assertEquals(1, dismissed)
        assertEquals(0, confirmed)
        onNodeWithText("Entregar").performClick()
        assertEquals(1, confirmed)
    }
}
