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

@Composable
fun TopBar(
    activeProject: String?,
    examples: List<Example>,
    onExampleSelected: (Example) -> Unit,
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
            ExamplesMenu(examples, onExampleSelected)
        }
    }
}

@Composable
private fun ExamplesMenu(examples: List<Example>, onSelected: (Example) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("Exemplos ▾") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            examples.forEach { example ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(example.title, style = MaterialTheme.typography.bodyLarge)
                            Text(example.description, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    onClick = { expanded = false; onSelected(example) },
                )
            }
        }
    }
}
