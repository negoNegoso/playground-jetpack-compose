package dev.playground.app.ui.components.classroom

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
import dev.playground.classroom.protocol.SemesterOption
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.SecondaryButton

/**
 * Escolha do semestre na entrada da aula. Tocar numa linha escolhe; "Agora não" e fechar a janela
 * escolhem sem semestre. Só aparece uma vez por conexão (o controlador guarda a escolha).
 */
@Composable
fun SemesterChoiceDialog(options: List<SemesterOption>, onChoose: (String?) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoose(null) },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text("Qual é o seu semestre?", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                options.forEach { option ->
                    Text(
                        option.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { onChoose(option.id) }
                            .padding(vertical = AcademicTheme.spacing.listRowComfortable),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            SecondaryButton(onClick = { onChoose(null) }) { Text("Agora não", style = MaterialTheme.typography.labelLarge) }
        },
    )
}
