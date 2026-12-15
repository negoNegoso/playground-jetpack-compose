package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.presentation.ProblemUiState
import dev.playground.teacher.presentation.ServerUiState
import dev.playground.teacher.ui.components.AnnouncementDialog
import dev.playground.teacher.ui.components.ConnectionPanel
import dev.playground.teacher.ui.components.ProblemsList
import dev.playground.teacher.ui.components.SemesterNameDialog
import dev.playground.teacher.update.LibraryState
import kotlin.test.Test
import kotlin.test.assertEquals

/** Componentes do app do professor em janela pequena (360 dp), conforme a regra de responsividade. */
@OptIn(ExperimentalTestApi::class)
class TeacherComponentsTest {
    @Test
    fun painelDeConexaoMostraEnderecosEAtualiza() = runComposeUiTest {
        var refreshed = 0
        var notice: Boolean? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) {
                    ConnectionPanel(
                        server = ServerUiState.Running(listOf("192.168.0.10")),
                        showMonitoringNotice = true,
                        onShowNoticeChange = { notice = it },
                        onRefreshAddresses = { refreshed++ },
                        studentUpdate = LibraryState.Empty,
                        onDownloadUpdate = {},
                        onImportUpdate = {},
                    )
                }
            }
        }
        onNodeWithText("192.168.0.10").assertIsDisplayed()
        onNodeWithText("Atualizar endereços").performClick()
        assertEquals(1, refreshed)
        onNode(isToggleable()).performClick()
        assertEquals(false, notice)
    }

    @Test
    fun painelDeConexaoExplicaFalhaESemRede() = runComposeUiTest {
        var server: ServerUiState by mutableStateOf(ServerUiState.Failed("Porta em uso"))
        setContent {
            AcademicTheme {
                ConnectionPanel(server, true, {}, {}, LibraryState.Empty, {}, {})
            }
        }
        onNodeWithText("Porta em uso").assertIsDisplayed()
        server = ServerUiState.Running(emptyList())
        onNodeWithText("Nenhuma rede encontrada. Confira o cabo ou o Wi-Fi.").assertIsDisplayed()
        server = ServerUiState.Starting
        onNodeWithText("Abrindo a aula na rede…").assertIsDisplayed()
    }

    @Test
    fun nomeDoSemestreSoSalvaPreenchidoESemEspacos() = runComposeUiTest {
        var saved: String? = null
        var dismissed = 0
        setContent {
            AcademicTheme { SemesterNameDialog(isNew = true, initialName = "", onSave = { saved = it }, onDismiss = { dismissed++ }) }
        }
        onNodeWithText("Novo semestre").assertIsDisplayed()
        onNodeWithText("Salvar").assertIsNotEnabled()
        onNodeWithText("Nome do semestre").performTextInput("  2026/2  ")
        onNodeWithText("Salvar").assertIsEnabled().performClick()
        assertEquals("2026/2", saved)
        assertEquals(1, dismissed)
    }

    @Test
    fun renomearSemestreLimitaA40Caracteres() = runComposeUiTest {
        var saved: String? = null
        setContent {
            AcademicTheme { SemesterNameDialog(isNew = false, initialName = "2026/2", onSave = { saved = it }, onDismiss = {}) }
        }
        onNodeWithText("Renomear semestre").assertIsDisplayed()
        onNodeWithText("2026/2").performTextReplacement("x".repeat(50))
        onNodeWithText("Salvar").performClick()
        assertEquals("x".repeat(40), saved)
    }

    @Test
    fun avisoSoEnviaComTexto() = runComposeUiTest {
        var sent: String? = null
        setContent { AcademicTheme { AnnouncementDialog("a turma", onSend = { sent = it }, onDismiss = {}) } }
        onNodeWithText("Aviso para a turma").assertIsDisplayed()
        onNodeWithText("Enviar").assertIsNotEnabled()
        onNodeWithText("Ex.: Faltam 10 minutos para entregar.").performTextInput("Faltam 5 minutos")
        onNodeWithText("Enviar").performClick()
        assertEquals("Faltam 5 minutos", sent)
    }

    @Test
    fun listaDeProblemasMostraLocalOuVazio() = runComposeUiTest {
        var problems by mutableStateOf(emptyList<ProblemUiState>())
        setContent { AcademicTheme { ProblemsList(problems) } }
        onNodeWithText("Nenhum problema.").assertIsDisplayed()
        problems = listOf(ProblemUiState("Unresolved reference", "Main.kt:3", isError = true))
        onNodeWithText("Main.kt:3").assertIsDisplayed()
        onNodeWithText("Unresolved reference").assertIsDisplayed()
    }
}
