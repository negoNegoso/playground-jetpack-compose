package dev.playground.app.ui.components.exam

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.playground.app.exam.PasteGuard
import dev.playground.app.exam.ProvideGuardedClipboard
import dev.playground.app.presentation.EssayUiState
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
 *
 * Na dissertativa o enunciado ocupa no máximo metade da altura (rola se passar) e a caixa estica no
 * resto, com "Salvo há…" e o contador sempre à vista no pé do painel.
 */
@Composable
fun ExamPanel(state: ExamPanelUiState, pasteGuard: PasteGuard, actions: ExamPanelActions, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Column(modifier.fillMaxSize()) {
        state.failure?.let { failure ->
            StatusPill(failure, PillTone.Warning, Modifier.padding(spacing.stackMd))
            return@Column
        }
        ExamQuestionTabs(state.tabs, state.selected, actions::select)
        // Cada questão (de cada prova) tem a sua rolagem, o seu cursor e o seu texto.
        key(state.examId, state.selected) {
            val essay = state.essay
            if (essay != null) {
                EssayQuestion(state, essay, pasteGuard, actions, Modifier.weight(1f))
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(spacing.stackMd),
                    verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
                ) {
                    QuestionStatement(state.statement, state.image, onOpenImage = { actions.openImage(state.selected) })
                    state.project?.let { project ->
                        PrimaryButton(onClick = { actions.openProject(state.selected) }, enabled = project.entryFile != null) {
                            Text(project.openLabel, style = MaterialTheme.typography.labelLarge)
                        }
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

/**
 * Dissertativa: enunciado em cima (até [STATEMENT_MAX_SHARE] da altura, com rolagem própria) e a caixa
 * esticada no resto. O texto da caixa fica aqui, em estado local, e vai ao ViewModel a cada mudança:
 * se viesse de volta pelo `StateFlow` (assíncrono), a digitação rápida perderia letras ou o cursor pularia.
 * Volta a ler o texto do ViewModel quando a caixa liga ou desliga (pastas abriram, prova encerrou).
 */
@Composable
private fun EssayQuestion(
    state: ExamPanelUiState,
    essay: EssayUiState,
    pasteGuard: PasteGuard,
    actions: ExamPanelActions,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    var text by remember(essay.enabled) { mutableStateOf(essay.text) }
    BoxWithConstraints(modifier.fillMaxWidth().padding(spacing.stackMd)) {
        val statementMaxHeight = maxHeight * STATEMENT_MAX_SHARE
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.stackMd)) {
            Column(Modifier.heightIn(max = statementMaxHeight).verticalScroll(rememberScrollState())) {
                QuestionStatement(state.statement, state.image, onOpenImage = { actions.openImage(state.selected) })
            }
            ProvideGuardedClipboard(pasteGuard, actions::onPasteBlocked) {
                EssayAnswerField(
                    value = text,
                    onValueChange = { typed ->
                        text = typed.take(essay.maxLength)
                        actions.typeAnswer(text)
                    },
                    savedText = essay.savedText,
                    counterText = essay.counterText,
                    enabled = essay.enabled,
                    modifier = Modifier.weight(1f),
                    fillHeight = true,
                )
            }
            essay.saveError?.let { StatusPill(it, PillTone.Warning) }
        }
    }
}

/** Fração da altura do painel que o enunciado da dissertativa pode ocupar; o resto é da caixa. */
private const val STATEMENT_MAX_SHARE = 0.5f
