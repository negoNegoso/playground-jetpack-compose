package dev.playground.teacher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.EssayAnswerField
import dev.playground.designsystem.components.EssayQuestionBody
import dev.playground.designsystem.components.ExamBand
import dev.playground.designsystem.components.ExamBandUiState
import dev.playground.designsystem.components.ExamQuestionTabs
import dev.playground.designsystem.components.ImageViewerDialog
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelTabs
import dev.playground.designsystem.components.PlaygroundDialog
import dev.playground.designsystem.components.PracticalQuestionBody
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StatementImageUiState
import dev.playground.designsystem.components.decodeStatementImage
import dev.playground.teacher.presentation.CheckItem
import dev.playground.teacher.presentation.ExamPreviewUiState
import dev.playground.teacher.presentation.PreviewQuestionUiState
import kotlin.math.roundToInt

/** Título da janela da prévia. */
const val EXAM_PREVIEW_TITLE = "Prévia da prova · como o aluno vê"

/**
 * Janela "Prévia da prova · como o aluno vê" (janela própria e redimensionável, [PlaygroundDialog]):
 * a prova como o aluno verá, com os mesmos componentes da tela do aluno, numa largura simulada de
 * 360, 720 ou 1280 dp, e ao lado a "Conferência". "Está correta" e fechar a janela chamam [onClose];
 * "Voltar e editar" chama [onEdit]. Clicar numa imagem a amplia em outra janela. Nada compila aqui.
 */
@Composable
fun ExamPreviewWindow(state: ExamPreviewUiState, onClose: () -> Unit, onEdit: () -> Unit) {
    var viewer by remember(state) { mutableStateOf<Int?>(null) }
    val window = AcademicSizes.examPreviewWindow
    PlaygroundDialog(
        title = EXAM_PREVIEW_TITLE,
        onDismiss = onClose,
        width = window.width.value.roundToInt(),
        height = window.height.value.roundToInt(),
        resizable = true,
    ) {
        ExamPreviewContent(state, onClose, onEdit, onOpenImage = { viewer = it }, Modifier.weight(1f))
    }
    viewer?.let { index ->
        val image = state.questions.getOrNull(index)?.image as? StatementImageUiState.Ready
        // Bytes que não decodificam não abrem nada: o enunciado já mostra o aviso no lugar da imagem.
        val bitmap = remember(image) { image?.let { decodeStatementImage(it.bytes) } }
        if (bitmap != null) ImageViewerDialog("Questão ${index + 1} · imagem", bitmap) { viewer = null }
    }
}

/**
 * Conteúdo da [ExamPreviewWindow], separado da janela para testar (o CI não tem tela). Janela larga
 * ([WindowWidthClass.Expanded]): prévia e conferência lado a lado. Mais estreita: abas "Prova" e
 * "Conferência". Os botões ficam sempre no pé. [onOpenImage] recebe o índice da questão.
 */
@Composable
internal fun ExamPreviewContent(
    state: ExamPreviewUiState,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onOpenImage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    var chosenWidth by remember { mutableStateOf<Dp?>(null) }
    var selected by remember(state.templateId) { mutableStateOf(0) }
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = AcademicBreakpoints.widthClassOf(maxWidth) == WindowWidthClass.Expanded
            val frameArea = if (wide) maxWidth - AcademicSizes.examCheckPanelWidth - spacing.gutter else maxWidth
            val widths = AcademicSizes.studentPreviewWidths
            // Até o professor escolher, a maior largura que cabe sem rolar; se nem a menor cabe, a área toda
            // (já é uma janela estreita) e nenhuma largura marcada. Escolhida e maior que a área, rola na horizontal.
            val current = chosenWidth ?: widths.lastOrNull { it <= frameArea }
            val frameWidth = current ?: frameArea
            val student: @Composable (Modifier) -> Unit = { studentModifier ->
                Column(studentModifier, verticalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
                    WidthChooser(widths, current) { chosenWidth = it }
                    StudentFrame(state, selected, { selected = it }, frameWidth, onOpenImage, Modifier.weight(1f))
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(spacing.gutter)) {
                    student(Modifier.weight(1f).fillMaxHeight())
                    CheckList(state.checks, showTitle = true, Modifier.width(AcademicSizes.examCheckPanelWidth).fillMaxHeight())
                }
            } else {
                var tab by remember { mutableStateOf(0) }
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
                    PanelTabs(listOf("Prova", "Conferência"), tab, { tab = it })
                    if (tab == 0) {
                        student(Modifier.weight(1f).fillMaxWidth())
                    } else {
                        CheckList(state.checks, showTitle = false, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.stackSm, Alignment.End)) {
            SecondaryButton(onClick = onEdit) { Text("Voltar e editar", style = MaterialTheme.typography.labelLarge) }
            PrimaryButton(onClick = onClose) { Text("Está correta", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/**
 * Escolha da largura simulada da janela do aluno: "360 dp", "720 dp", "1280 dp"; [current] nula: nenhuma marcada.
 * Em janela estreita os botões descem para a linha de baixo, nunca ficam cortados.
 */
@Composable
private fun WidthChooser(widths: List<Dp>, current: Dp?, onChoose: (Dp) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Janela do aluno", style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.textMuted)
        widths.forEach { width ->
            val label = "${width.value.roundToInt()} dp"
            val isCurrent = width == current
            val semantics = Modifier.semantics { selected = isCurrent }
            if (isCurrent) {
                PrimaryButton(onClick = { onChoose(width) }, semantics, size = ButtonSize.Small) { Text(label) }
            } else {
                SecondaryButton(onClick = { onChoose(width) }, semantics, size = ButtonSize.Small) { Text(label) }
            }
        }
    }
}

/**
 * A tela da prova do aluno em [width]: faixa com o tempo parado, abas das questões e a questão aberta,
 * com a caixa de resposta desabilitada. Mais larga que a área, rola na horizontal.
 */
@Composable
private fun StudentFrame(
    state: ExamPreviewUiState,
    selected: Int,
    onSelect: (Int) -> Unit,
    width: Dp,
    onOpenImage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        PanelCard(Modifier.width(width).fillMaxHeight()) {
            ExamBand(ExamBandUiState(state.title, state.timeText, receiptText = null, refusal = null, canSubmitNow = false), onSubmitNow = {})
            HorizontalDivider(color = AcademicTheme.colors.divider)
            ExamQuestionTabs(state.questions.map { it.tab }, selected, onSelect)
            val question = state.questions.getOrNull(selected) ?: return@PanelCard
            key(selected) { QuestionBody(question, state.answerCounterText, onOpenImage = { onOpenImage(selected) }, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun QuestionBody(question: PreviewQuestionUiState, counterText: String, onOpenImage: () -> Unit, modifier: Modifier) {
    if (question.isEssay) {
        EssayQuestionBody(question.statement, question.image, onOpenImage, modifier) {
            EssayAnswerField(
                value = "",
                onValueChange = {},
                savedText = null,
                counterText = counterText,
                enabled = false,
                modifier = Modifier.weight(1f),
                fillHeight = true,
            )
        }
    } else {
        PracticalQuestionBody(question.statement, question.image, onOpenImage, modifier) { ProjectFiles(question.projectFiles) }
    }
}

/** Projeto da prática: "Ver arquivos" mostra a lista (no aluno, o botão abre o projeto no editor). */
@Composable
private fun ProjectFiles(files: List<String>) {
    val muted = AcademicTheme.colors.textMuted
    if (files.isEmpty()) {
        Text("Questão sem projeto.", style = MaterialTheme.typography.bodyMedium, color = muted)
        return
    }
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        SecondaryButton(onClick = { open = !open }) {
            Text(if (open) "Esconder arquivos" else "Ver arquivos", style = MaterialTheme.typography.labelLarge)
        }
        if (open) files.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.text) }
    }
}

/** "Conferência": um item por linha, "✓" no que está certo e "!" no problema ou aviso (nada bloqueia). */
@Composable
private fun CheckList(items: List<CheckItem>, showTitle: Boolean, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    val colors = AcademicTheme.colors
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(spacing.stackSm),
        verticalArrangement = Arrangement.spacedBy(spacing.stackSm),
    ) {
        if (showTitle) Text("Conferência", style = MaterialTheme.typography.titleSmall, color = colors.text)
        items.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
                Text(
                    if (item.ok) "✓" else "!",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (item.ok) colors.success else colors.warning,
                )
                Text(item.text, style = MaterialTheme.typography.bodyMedium, color = colors.text)
            }
        }
    }
}
