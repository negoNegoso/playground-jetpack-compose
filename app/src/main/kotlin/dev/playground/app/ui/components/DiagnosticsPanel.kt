package dev.playground.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.engine.Severity

/** Lista de erros e avisos. Clicar num item leva ao arquivo e à linha. */
@Composable
fun DiagnosticsPanel(
    diagnostics: List<DiagnosticItem>,
    onDiagnosticClick: (DiagnosticItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize().padding(vertical = 4.dp)) {
        if (diagnostics.isEmpty()) {
            item { Text("Nenhum erro ou aviso.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp)) }
        }
        items(diagnostics) { DiagnosticRow(it, onClick = { onDiagnosticClick(it) }) }
    }
}

@Composable
private fun DiagnosticRow(item: DiagnosticItem, onClick: () -> Unit) {
    val diagnostic = item.diagnostic
    val color = when (diagnostic.severity) {
        Severity.ERROR -> MaterialTheme.colorScheme.error
        Severity.WARNING -> MaterialTheme.colorScheme.tertiary
        Severity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val location = listOfNotNull(item.workspacePath, diagnostic.line, diagnostic.column).joinToString(":")
    val label = if (diagnostic.severity == Severity.ERROR) "erro" else "aviso"
    Text(
        text = "$label $location  ${diagnostic.message.lineSequence().first()}",
        color = color,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = item.workspacePath != null && diagnostic.line != null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
