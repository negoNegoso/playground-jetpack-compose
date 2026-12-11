package dev.playground.app.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.playground.engine.Diagnostic
import dev.playground.engine.Severity

@Composable
fun DiagnosticsPanel(diagnostics: List<Diagnostic>, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(8.dp)) {
        if (diagnostics.isEmpty()) {
            item { Text("Nenhum erro ou aviso.", style = MaterialTheme.typography.bodySmall) }
        }
        items(diagnostics) { DiagnosticRow(it) }
    }
}

@Composable
private fun DiagnosticRow(diagnostic: Diagnostic) {
    val color = when (diagnostic.severity) {
        Severity.ERROR -> MaterialTheme.colorScheme.error
        Severity.WARNING -> MaterialTheme.colorScheme.tertiary
        Severity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val location = listOfNotNull(diagnostic.file, diagnostic.line, diagnostic.column).joinToString(":")
    val label = if (diagnostic.severity == Severity.ERROR) "erro" else "aviso"
    Text(
        text = "$label $location  ${diagnostic.message.lineSequence().first()}",
        color = color,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}
