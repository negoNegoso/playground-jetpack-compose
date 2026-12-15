package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton

/** Nome de um semestre, novo ou em renomeação. A regra de nome (único, até 40) fica no SemesterStore. */
@Composable
fun SemesterNameDialog(
    isNew: Boolean,
    initialName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = {
            Text(
                if (isNew) "Novo semestre" else "Renomear semestre",
                style = MaterialTheme.typography.headlineSmall,
                color = AcademicTheme.colors.text,
            )
        },
        text = {
            TextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text("Nome do semestre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            PrimaryButton(onClick = { onSave(name.trim()); onDismiss() }, enabled = name.isNotBlank()) {
                Text("Salvar", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        },
    )
}
