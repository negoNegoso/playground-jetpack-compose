package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton

/** Escreve um aviso para a turma ou para um aluno ([recipient] é o texto "para quem"). */
@Composable
fun AnnouncementDialog(recipient: String, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text("Aviso para $recipient", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text) },
        text = {
            TextField(
                value = text,
                onValueChange = { text = it.take(2_000) },
                placeholder = { Text("Ex.: Faltam 10 minutos para entregar.") },
                modifier = Modifier.fillMaxWidth().heightIn(min = AcademicSizes.textAreaMinHeight),
            )
        },
        confirmButton = {
            PrimaryButton(onClick = { onSend(text); onDismiss() }, enabled = text.isNotBlank()) {
                Text("Enviar", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            SecondaryButton(onClick = onDismiss) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
        },
    )
}
