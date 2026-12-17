package dev.playground.teacher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.presentation.ExamComputerChoice

/**
 * "Aplicar para quem?" (regra 3 da etapa 4): todos os conectados, um semestre
 * ou computadores escolhidos. Quem já está em outra prova também recebe (v3.0.0). Tocar numa linha aplica e fecha; "Escolher computadores"
 * abre a lista de marcar. Tudo rola se a janela for baixa.
 */
@Composable
fun ApplyExamDialog(
    examTitle: String,
    semesters: List<Semester>,
    computers: List<ExamComputerChoice>,
    onApply: (ExamTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var choosingComputers by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val apply = { target: ExamTarget -> onApply(target); onDismiss() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text("Aplicar \"$examTitle\" para", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text)
        },
        text = {
            if (choosingComputers) {
                ComputerChecklist(computers, selected) { id ->
                    selected = if (id in selected) selected - id else selected + id
                }
            } else {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    TargetRow("Todos os conectados") { apply(ExamTarget.AllFree) }
                    semesters.forEach { semester ->
                        TargetRow("Semestre ${semester.name}") { apply(ExamTarget.Semester(semester.id)) }
                    }
                    if (computers.isNotEmpty()) {
                        TargetRow("Escolher computadores… (${computers.size} conectados)") { choosingComputers = true }
                    }
                }
            }
        },
        confirmButton = {
            if (choosingComputers) {
                // Só ids que ainda estão na lista (alguém pode ter saído durante a escolha).
                val valid = computers.filter { it.id in selected }.mapTo(mutableSetOf()) { it.id }
                PrimaryButton(onClick = { apply(ExamTarget.Computers(valid)) }, enabled = valid.isNotEmpty()) {
                    Text("Aplicar para ${valid.size}", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        dismissButton = {
            if (choosingComputers) {
                SecondaryButton(onClick = { choosingComputers = false }) { Text("Voltar", style = MaterialTheme.typography.labelLarge) }
            } else {
                SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
            }
        },
    )
}

@Composable
private fun ComputerChecklist(
    computers: List<ExamComputerChoice>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
    ) {
        Text(
            "Escolha os computadores. Só os conectados aparecem.",
            style = MaterialTheme.typography.bodyMedium,
            color = AcademicTheme.colors.textMuted,
        )
        if (computers.isEmpty()) {
            Text("Nenhum computador conectado.", style = MaterialTheme.typography.bodyLarge, color = AcademicTheme.colors.text)
        }
        computers.forEach { computer ->
            ComputerRow(computer, checked = computer.id in selected) { onToggle(computer.id) }
        }
    }
}

@Composable
private fun ComputerRow(computer: ExamComputerChoice, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = AcademicTheme.spacing.listRowVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) {
            Text(computer.name, style = MaterialTheme.typography.bodyLarge, color = AcademicTheme.colors.text)
            Text(computer.detail, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
        }
    }
}

@Composable
private fun TargetRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = AcademicTheme.colors.text,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = AcademicTheme.spacing.listRowComfortable),
    )
}
