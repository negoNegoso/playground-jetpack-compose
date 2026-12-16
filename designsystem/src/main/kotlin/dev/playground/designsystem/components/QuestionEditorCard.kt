package dev.playground.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass

/** Textos e imagem de uma questão no editor do professor, prontos para a tela. */
@Immutable
data class QuestionEditorUiState(
    /** Número exibido ("Questão N"), a partir de 1. */
    val number: Int,
    /** Rótulo do tipo: "Dissertativa" ou "Prática". */
    val kindLabel: String,
    /** Questão prática (chip azulado); false é dissertativa (chip rosado). */
    val isPractical: Boolean,
    /** Enunciado digitado, mostrado no campo de texto. */
    val statement: String,
    /** Imagem já decodificada para a miniatura; null quando não há imagem. */
    val image: ImageBitmap?,
    /** Legenda da miniatura (nome e tamanho). */
    val imageCaption: String?,
    /** Motivo da imagem recusada, mostrado em vermelho abaixo do campo. */
    val imageError: String?,
    /** Resumo do projeto anexado (ex.: "4 arquivos · 12 KB"); null quando não há projeto. */
    val projectSummary: String?,
    /** A questão pode subir (não é a primeira). */
    val canMoveUp: Boolean,
    /** A questão pode descer (não é a última). */
    val canMoveDown: Boolean,
)

/** Ações do [QuestionEditorCard]. "Trocar" imagem/projeto chama [onPickImage]/[onPickProject]. */
class QuestionEditorActions(
    /** Chamada com o novo texto do enunciado a cada edição. */
    val onStatementChange: (String) -> Unit,
    /** Escolher ou trocar a imagem da questão. */
    val onPickImage: () -> Unit,
    /** Tirar a imagem da questão (ou limpar o erro dela). */
    val onRemoveImage: () -> Unit,
    /** Escolher ou trocar a pasta do projeto. */
    val onPickProject: () -> Unit,
    /** Tirar o projeto da questão. */
    val onRemoveProject: () -> Unit,
    /** Subir a questão uma posição. */
    val onMoveUp: () -> Unit,
    /** Descer a questão uma posição. */
    val onMoveDown: () -> Unit,
    /** Excluir a questão. */
    val onRemove: () -> Unit,
)

private val ThumbnailSize = 64.dp

/**
 * Cartão de uma questão no editor da prova: cabeçalho "Questão N" com o tipo, enunciado,
 * imagem e projeto. Em largura [WindowWidthClass.Compact] mover e excluir vão para o menu "⋮".
 */
@Composable
fun QuestionEditorCard(
    state: QuestionEditorUiState,
    actions: QuestionEditorActions,
    modifier: Modifier = Modifier,
) {
    PanelCard(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = AcademicBreakpoints.widthClassOf(maxWidth) == WindowWidthClass.Compact
            Column(
                Modifier.padding(AcademicTheme.spacing.stackMd),
                verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackMd),
            ) {
                QuestionHeader(state, actions, compact)
                StatementField(state, actions)
                ImageAttachmentField(state, actions)
                ProjectAttachmentField(state.projectSummary, actions)
            }
        }
    }
}

@Composable
private fun QuestionHeader(state: QuestionEditorUiState, actions: QuestionEditorActions, compact: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        Text("Questão ${state.number}", style = MaterialTheme.typography.titleSmall, color = AcademicTheme.colors.text)
        KindChip(state)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (compact) {
                OverflowMenuButton(
                    options = buildList {
                        if (state.canMoveUp) add(MenuOption("Mover para cima", onClick = actions.onMoveUp))
                        if (state.canMoveDown) add(MenuOption("Mover para baixo", onClick = actions.onMoveDown))
                        add(MenuOption("Excluir", onClick = actions.onRemove))
                    },
                    description = "Mais ações da questão ${state.number}",
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm), verticalAlignment = Alignment.CenterVertically) {
                    MoveButton("↑", "Mover questão ${state.number} para cima", state.canMoveUp, actions.onMoveUp)
                    MoveButton("↓", "Mover questão ${state.number} para baixo", state.canMoveDown, actions.onMoveDown)
                    SecondaryButton(onClick = actions.onRemove, size = ButtonSize.Small) {
                        Text("Excluir", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveButton(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    SecondaryButton(
        onClick = onClick,
        enabled = enabled,
        size = ButtonSize.Small,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Text(symbol, style = MaterialTheme.typography.labelLarge)
    }
}

/** Chip do tipo: rosado (marca) para dissertativa, azulado (container secundário) para prática. */
@Composable
private fun KindChip(state: QuestionEditorUiState) {
    val scheme = MaterialTheme.colorScheme
    val (background, content) = if (state.isPractical) {
        scheme.secondaryContainer to scheme.onSecondaryContainer
    } else {
        AcademicTheme.colors.brandTint to scheme.primary
    }
    Surface(color = background, contentColor = content, shape = AcademicTheme.pill) {
        Text(
            state.kindLabel,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = AcademicTheme.spacing.listRowComfortable, vertical = AcademicTheme.spacing.stackXs),
        )
    }
}

@Composable
private fun StatementField(state: QuestionEditorUiState, actions: QuestionEditorActions) {
    val extra = AcademicTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        FieldLabel("Enunciado")
        TextField(
            value = state.statement,
            onValueChange = actions.onStatementChange,
            minLines = 4,
            textStyle = MaterialTheme.typography.bodyLarge,
            shape = MaterialTheme.shapes.medium,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = extra.inputBackground,
                unfocusedContainerColor = extra.inputBackground,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = extra.brand,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.text)
}

/** Campo "Imagem": miniatura com legenda, Trocar e Remover; ou botão de escolher com a dica de formato. */
@Composable
private fun ImageAttachmentField(state: QuestionEditorUiState, actions: QuestionEditorActions) {
    Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        FieldLabel("Imagem")
        val image = state.image
        if (image != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
                Image(
                    bitmap = image,
                    contentDescription = "Imagem da questão ${state.number}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(ThumbnailSize).clip(MaterialTheme.shapes.small),
                )
                Text(
                    state.imageCaption.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AcademicTheme.colors.textMuted,
                    modifier = Modifier.weight(1f),
                )
                ReplaceRemoveButtons(actions.onPickImage, actions.onRemoveImage)
            }
        } else {
            AttachRow(
                "Escolher imagem…",
                "PNG ou JPEG, até 500 KB",
                actions.onPickImage,
                // Imagem recusada ou sumida: dá para deixar a questão sem imagem.
                onRemove = actions.onRemoveImage.takeIf { state.imageError != null },
            )
        }
        state.imageError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Campo "Projeto da questão": faixa com o resumo, Trocar e Remover; ou botão de escolher a pasta. */
@Composable
private fun ProjectAttachmentField(summary: String?, actions: QuestionEditorActions) {
    Column(verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        FieldLabel("Projeto da questão")
        if (summary != null) {
            Surface(color = AcademicTheme.colors.inputBackground, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(AcademicTheme.spacing.stackSm).heightIn(min = AcademicSizes.attachmentRowMinHeight),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
                ) {
                    Text(summary, style = MaterialTheme.typography.bodyMedium, color = AcademicTheme.colors.text, modifier = Modifier.weight(1f))
                    ReplaceRemoveButtons(actions.onPickProject, actions.onRemoveProject)
                }
            }
        } else {
            AttachRow("Escolher pasta do projeto…", "opcional", actions.onPickProject)
        }
    }
}

@Composable
private fun AttachRow(label: String, hint: String, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SecondaryButton(onClick = onClick, size = ButtonSize.Small) { Text(label, style = MaterialTheme.typography.labelLarge) }
        if (onRemove != null) {
            SecondaryButton(onClick = onRemove, size = ButtonSize.Small) { Text("Remover", style = MaterialTheme.typography.labelLarge) }
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
    }
}

@Composable
private fun ReplaceRemoveButtons(onReplace: () -> Unit, onRemove: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackXs)) {
        SecondaryButton(onClick = onReplace, size = ButtonSize.Small) { Text("Trocar", style = MaterialTheme.typography.labelLarge) }
        SecondaryButton(onClick = onRemove, size = ButtonSize.Small) { Text("Remover", style = MaterialTheme.typography.labelLarge) }
    }
}
