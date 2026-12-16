package dev.playground.app.ui.components.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.playground.app.exam.PasteGuard
import dev.playground.app.exam.ProvideGuardedClipboard
import dev.playground.app.presentation.ExamPanelUiState
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.EssayAnswerField
import dev.playground.designsystem.components.ExamQuestionTabs
import dev.playground.designsystem.components.ImageViewerDialog
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.QuestionStatement
import dev.playground.designsystem.components.StatusPill
import dev.playground.designsystem.components.decodeStatementImage

/** Eventos do painel "Prova", agrupados como os da tela principal. */
interface ExamPanelActions {
    /** Abre a aba da questão [index] (começa em 0). */
    fun select(index: Int)

    /** O aluno mudou o texto da caixa da dissertativa aberta. */
    fun typeAnswer(text: String)

    /** Abre no editor o projeto da prática [index]. */
    fun openProject(index: Int)

    /** Amplia a imagem do enunciado da questão [index]. */
    fun openImage(index: Int)

    /** Fecha a imagem ampliada. */
    fun closeImage()

    /** O modo prova barrou uma cola de fora na caixa de resposta. */
    fun onPasteBlocked()
}

/**
 * Painel "Prova": abas das questões e, abaixo, o enunciado da questão aberta com a imagem, a caixa
 * "Sua resposta" (dissertativa) ou o botão que abre o projeto (prática). A caixa usa o mesmo
 * bloqueio de colar de fora do editor ([ProvideGuardedClipboard] com [pasteGuard]): só entra o
 * que foi copiado dentro do playground.
 */
@Composable
fun ExamPanel(state: ExamPanelUiState, pasteGuard: PasteGuard, actions: ExamPanelActions, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Column(modifier.fillMaxSize()) {
        ExamQuestionTabs(state.tabs, state.selected, actions::select)
        // Cada questão tem a sua rolagem e o seu cursor.
        key(state.selected) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(spacing.stackMd),
                verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
            ) {
                QuestionStatement(state.statement, state.image, onOpenImage = { actions.openImage(state.selected) })
                state.essay?.let { essay ->
                    ProvideGuardedClipboard(pasteGuard, actions::onPasteBlocked) {
                        EssayAnswerField(
                            value = essay.text,
                            onValueChange = actions::typeAnswer,
                            savedText = essay.savedText,
                            counterText = essay.counterText,
                            enabled = essay.enabled,
                        )
                    }
                    essay.saveError?.let { StatusPill(it, PillTone.Warning) }
                }
                state.project?.let { project ->
                    PrimaryButton(onClick = { actions.openProject(state.selected) }, enabled = project.entryFile != null) {
                        Text(project.openLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
    state.imageViewer?.let { viewer ->
        // Bytes que não decodificam não abrem nada: o enunciado já mostra o aviso no lugar da imagem.
        val bitmap = remember(viewer) { decodeStatementImage(viewer.bytes) }
        if (bitmap != null) ImageViewerDialog(viewer.title, bitmap, actions::closeImage)
    }
}
