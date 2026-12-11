package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.app.examples.Example
import dev.playground.app.export.ExportTarget

/** Itens de um menu suspenso simples: rótulo, descrição opcional e ação. */
data class MenuOption(val title: String, val description: String? = null, val onClick: () -> Unit)

@Composable
fun TopBar(
    activeProject: String?,
    activeFile: String?,
    examples: List<Example>,
    onExampleSelected: (Example) -> Unit,
    onExport: (ExportTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Compose Playground", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(16.dp))
            Text(
                "Projeto em preview: ${activeProject ?: "raiz"}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            ExamModeBadge()
            Spacer(Modifier.width(8.dp))
            DropdownButton(
                label = "Exportar ▾",
                options = listOfNotNull(
                    activeFile?.let { MenuOption("Arquivo aberto", it) { onExport(ExportTarget.SingleFile(it)) } },
                    activeProject?.let { MenuOption("Projeto atual (.zip)", it) { onExport(ExportTarget.Folder(it)) } },
                    MenuOption("Todos os arquivos (.zip)") { onExport(ExportTarget.Everything) },
                ),
            )
            DropdownButton(
                label = "Exemplos ▾",
                options = examples.map { MenuOption(it.title, it.description) { onExampleSelected(it) } },
            )
        }
    }
}

@Composable
private fun DropdownButton(label: String, options: List<MenuOption>) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text(label) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(option.title, style = MaterialTheme.typography.bodyLarge)
                            option.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    },
                    onClick = { expanded = false; option.onClick() },
                )
            }
        }
    }
}

/** Lembra o aluno de que colar conteúdo de fora não funciona. */
@Composable
private fun ExamModeBadge() {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
        Text(
            "Modo prova: só cola o que foi copiado aqui",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
