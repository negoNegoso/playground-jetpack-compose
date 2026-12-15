package dev.playground.teacher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.ExamTarget
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.SecondaryButton

/**
 * "Aplicar para quem?" (regra 3 da etapa 4): todos os alunos livres ou um semestre.
 * Tocar numa linha aplica e fecha. A lista rola se a janela for baixa.
 */
@Composable
fun ApplyExamDialog(
    examTitle: String,
    semesters: List<Semester>,
    onApply: (ExamTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text("Aplicar \"$examTitle\" para", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text)
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                TargetRow("Todos os alunos livres") { onApply(ExamTarget.AllFree); onDismiss() }
                semesters.forEach { semester ->
                    TargetRow("Semestre ${semester.name}") { onApply(ExamTarget.Semester(semester.id)); onDismiss() }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        },
    )
}

@Composable
private fun TargetRow(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = AcademicTheme.colors.text,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    )
}
