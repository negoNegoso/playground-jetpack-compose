package dev.playground.app.ui.components.classroom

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
import androidx.compose.ui.semantics.Role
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
            // Rola em janela baixa: com muitos semestres o último continua alcançável.
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Text(
                        option.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AcademicTheme.colors.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onChoose(option.id) }
                            .padding(vertical = AcademicTheme.spacing.stackSm + AcademicTheme.spacing.unit),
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
