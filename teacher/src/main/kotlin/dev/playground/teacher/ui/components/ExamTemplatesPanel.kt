package dev.playground.teacher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelHeader
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.presentation.ExamTemplateRow

/**
 * Lista das provas cadastradas (Professor-0-provas no canvas). Janela larga: tabela; janela estreita:
 * um cartão por prova, com as ações rolando na horizontal. Só desenha o que recebe. Prova incompleta mostra o
 * aviso e troca "Aplicar…" por "Editar": não dá para aplicar antes de corrigir. "Ver como o aluno" ([onPreview])
 * abre a prévia da prova, também na incompleta.
 */
@Composable
fun ExamTemplatesPanel(
    rows: List<ExamTemplateRow>,
    onApply: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onNew: () -> Unit,
    onPreview: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = RowActions(onApply, onEdit, onDuplicate, onPreview)
    PanelCard(modifier) {
        PanelHeader(title = "Provas cadastradas", trailing = {
            PrimaryButton(onClick = onNew, size = ButtonSize.Small) { Text("Nova prova") }
        })
        if (rows.isEmpty()) {
            Text(
                "Nenhuma prova cadastrada ainda.",
                style = MaterialTheme.typography.bodyMedium,
                color = AcademicTheme.colors.textMuted,
                modifier = Modifier.padding(horizontal = AcademicTheme.spacing.stackMd, vertical = AcademicTheme.spacing.stackSm),
            )
            return@PanelCard
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val wide = AcademicBreakpoints.widthClassOf(maxWidth) != WindowWidthClass.Compact
            Column(
                Modifier.padding(horizontal = AcademicTheme.spacing.stackMd),
                verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.gutter),
            ) {
                rows.forEach { row ->
                    if (wide) WideRow(row, actions) else NarrowRow(row, actions)
                }
            }
        }
    }
}

@Composable
private fun WideRow(row: ExamTemplateRow, actions: RowActions) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.gutter),
    ) {
        Text(row.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(3f))
        Text(row.timeText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.2f))
        Column(Modifier.weight(2f)) {
            Text(row.compositionText, style = MaterialTheme.typography.bodyMedium)
            row.incompleteText?.let { IncompleteText(it) }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        ) {
            Actions(row, actions)
        }
    }
}

@Composable
private fun NarrowRow(row: ExamTemplateRow, actions: RowActions) {
    Column(Modifier.fillMaxWidth()) {
        Text(row.title, style = MaterialTheme.typography.titleSmall)
        Text(
            "${row.timeText} · ${row.compositionText}",
            style = MaterialTheme.typography.bodySmall,
            color = AcademicTheme.colors.textMuted,
        )
        row.incompleteText?.let { IncompleteText(it) }
        Row(
            Modifier.padding(top = AcademicTheme.spacing.stackSm).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        ) {
            Actions(row, actions)
        }
    }
}

@Composable
private fun IncompleteText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

/** Ações de uma linha, juntas para não passar quatro lambdas soltos a cada linha. */
private class RowActions(
    val onApply: (String) -> Unit,
    val onEdit: (String) -> Unit,
    val onDuplicate: (String) -> Unit,
    val onPreview: (String) -> Unit,
)

/** Prova pronta: Aplicar…, Editar, Ver como o aluno e Duplicar. Incompleta: Editar (principal), Ver como o aluno e Duplicar. */
@Composable
private fun Actions(row: ExamTemplateRow, actions: RowActions) {
    if (row.incompleteText == null) {
        PrimaryButton(onClick = { actions.onApply(row.id) }, size = ButtonSize.Small) { Text("Aplicar…") }
        SecondaryButton(onClick = { actions.onEdit(row.id) }, size = ButtonSize.Small) { Text("Editar") }
    } else {
        PrimaryButton(onClick = { actions.onEdit(row.id) }, size = ButtonSize.Small) { Text("Editar") }
    }
    SecondaryButton(onClick = { actions.onPreview(row.id) }, size = ButtonSize.Small) { Text("Ver como o aluno") }
    SecondaryButton(onClick = { actions.onDuplicate(row.id) }, size = ButtonSize.Small) { Text("Duplicar") }
}
