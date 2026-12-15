package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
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
import dev.playground.designsystem.components.OVERFLOW_DESCRIPTION
import dev.playground.teacher.ui.components.TeacherTopBar
import dev.playground.updater.UpdateNotice
import kotlin.test.Test
import kotlin.test.assertEquals

/** Variações por largura desenhadas no canvas (artboard "Sistema · AppTopBar"). */
@OptIn(ExperimentalTestApi::class)
class TeacherTopBarTest {
    private var installs = 0

    private fun ComposeUiTest.bar(width: Dp) = setContent {
        AcademicTheme {
            Box(Modifier.width(width)) {
                TeacherTopBar(
                    onlineCount = 28,
                    offlineCount = 3,
                    raisedHandsCount = 2,
                    notice = "Aviso enviado para a turma",
                    selfUpdate = UpdateNotice("Versão 1.5.0 pronta", actionLabel = "Atualizar e reiniciar"),
                    onInstallSelfUpdate = { installs++ },
                )
            }
        }
    }

    @Test
    fun janelaGrandeMostraTudoNaLinha() = runComposeUiTest {
        bar(1280.dp)
        onNodeWithText("Playground Professor").assertIsDisplayed()
        onNodeWithText("Aviso enviado para a turma").assertIsDisplayed()
        onNodeWithText("28 online").assertIsDisplayed()
        onNodeWithText("2 mãos levantadas").assertIsDisplayed()
        onNodeWithText("3 fora da rede").assertIsDisplayed()
        onAllNodesWithContentDescription(OVERFLOW_DESCRIPTION).assertCountEquals(0)
    }

    @Test
    fun janelaMediaLevaAvisoEAtualizacaoParaOMenu() = runComposeUiTest {
        bar(720.dp)
        onNodeWithText("2 mãos").assertIsDisplayed()
        onNodeWithText("3 fora").assertIsDisplayed()
        onAllNodesWithText("Aviso enviado para a turma").assertCountEquals(0)
        onNodeWithContentDescription(OVERFLOW_DESCRIPTION).performClick()
        onNodeWithText("Aviso enviado para a turma").assertIsDisplayed()
        onNodeWithText("Atualizar e reiniciar").performClick()
        assertEquals(1, installs)
    }

    @Test
    fun janelaPequenaDesceContadoresParaSegundaLinha() = runComposeUiTest {
        bar(360.dp)
        onAllNodesWithText("Playground Professor").assertCountEquals(0)
        onNodeWithText("28 online").assertIsDisplayed()
        onNodeWithText("2 mãos levantadas").assertIsDisplayed()
        onNodeWithText("3 fora da rede").assertIsDisplayed()
        onNodeWithContentDescription(OVERFLOW_DESCRIPTION).assertIsDisplayed()
    }
}
