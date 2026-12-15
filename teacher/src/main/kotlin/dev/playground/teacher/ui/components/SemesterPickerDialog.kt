package dev.playground.teacher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.SecondaryButton

/** Escolha do semestre de um aluno (regra S5). Tocar numa linha troca e fecha. */
@Composable
fun SemesterPickerDialog(
    semesters: List<Semester>,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text("Trocar semestre", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "Sem semestre",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(null); onDismiss() }
                        .padding(vertical = AcademicTheme.spacing.listRowComfortable),
                )
                semesters.forEach { semester ->
                    Text(
                        semester.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onPick(semester.id); onDismiss() }
                            .padding(vertical = AcademicTheme.spacing.listRowComfortable),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        },
    )
}
