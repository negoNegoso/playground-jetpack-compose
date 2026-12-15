package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.presentation.ExamTemplateForm
import dev.playground.teacher.ui.components.ExamTemplateDialog
import dev.playground.teacher.ui.components.ExamTemplateDraft
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ExamTemplateDialogTest {

    @Test
    fun novaProvaSemPastaNaoSalva() = runComposeUiTest {
        setContent { AcademicTheme { Box(Modifier.width(360.dp)) { dialog(isNew = true, folder = null) } } }
        onNodeWithText("Salvar").assertIsNotEnabled()
        onNodeWithText("Nenhuma pasta escolhida").assertIsDisplayed()
        onNodeWithText(ExamTemplateForm.NO_FILES).assertIsDisplayed()
    }

    @Test
    fun editarProvaComTituloVazioMostraErroEMantemSalvarDesligado() = runComposeUiTest {
        setContent { AcademicTheme { Box(Modifier.width(1280.dp)) { dialog(isNew = false, folder = "prova-1") } } }
        onNodeWithText("Salvar").assertIsEnabled()
        onNodeWithText("Nome da prova").performTextClearance()
        onNodeWithText(ExamTemplateForm.EMPTY_TITLE).assertIsDisplayed()
        onNodeWithText("Salvar").assertIsNotEnabled()
    }

    @Test
    fun salvarDevolveTituloEDuracaoEscolhidos() = runComposeUiTest {
        var saved: ExamTemplateDraft? = null
        setContent {
            AcademicTheme {
                Box(Modifier.width(360.dp)) { dialog(isNew = false, folder = "prova-1", onSave = { saved = it }) }
            }
        }
        onNodeWithText("Nome da prova").performTextClearance()
        onNodeWithText("Nome da prova").performTextInput("Prova 3 · Estados")
        onNodeWithText("Sem horário").performClick()
        onNodeWithText("Salvar").performClick()
        assertEquals(ExamTemplateDraft("Prova 3 · Estados", null), saved)
    }

    @Test
    fun comHorarioForaDoLimiteDesligaSalvar() = runComposeUiTest {
        setContent { AcademicTheme { Box(Modifier.width(360.dp)) { dialog(isNew = false, folder = "prova-1") } } }
        onNodeWithText("Duração em minutos").performTextClearance()
        onNodeWithText("Duração em minutos").performTextInput("2")
        onNodeWithText(ExamTemplateForm.BAD_DURATION).assertIsDisplayed()
        onNodeWithText("Salvar").assertIsNotEnabled()
    }

    @androidx.compose.runtime.Composable
    private fun dialog(
        isNew: Boolean,
        folder: String?,
        onSave: (ExamTemplateDraft) -> Unit = {},
    ) {
        ExamTemplateDialog(
            isNew = isNew,
            initialTitle = if (isNew) "" else "Prova 2 · Layouts",
            initialDurationMinutes = 60,
            folderName = folder,
            onPickFolder = {},
            onSave = onSave,
            onDismiss = {},
        )
    }
}
