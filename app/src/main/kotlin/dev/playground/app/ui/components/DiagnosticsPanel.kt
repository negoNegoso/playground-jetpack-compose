package dev.playground.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.playground.app.presentation.DiagnosticItem
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill
import dev.playground.engine.Severity

/** Pílula de resumo (erros, avisos ou "Tudo certo"), mostrada no cabeçalho do painel. */
@Composable
fun DiagnosticsStatusPill(diagnostics: List<DiagnosticItem>) {
    val errors = diagnostics.count { it.diagnostic.severity == Severity.ERROR }
    when {
        errors > 0 -> StatusPill("$errors erro(s)", PillTone.Error)
        diagnostics.isNotEmpty() -> StatusPill("${diagnostics.size} aviso(s)", PillTone.Warning)
        else -> StatusPill("Tudo certo", PillTone.Success)
    }
}

/** Lista de erros e avisos. Clicar num item leva ao arquivo e à linha. */
@Composable
fun DiagnosticsPanel(
    diagnostics: List<DiagnosticItem>,
    onDiagnosticClick: (DiagnosticItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (diagnostics.isEmpty()) {
                item {
                    Text(
                        "Nenhum erro ou aviso.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AcademicTheme.colors.textMuted,
                        modifier = Modifier.padding(horizontal = AcademicTheme.spacing.stackMd, vertical = AcademicTheme.spacing.listRowComfortable),
                    )
                }
            }
            items(diagnostics) {
                DiagnosticRow(it, onClick = { onDiagnosticClick(it) })
                HorizontalDivider(color = AcademicTheme.colors.divider)
            }
        }
    }
}

@Composable
private fun DiagnosticRow(item: DiagnosticItem, onClick: () -> Unit) {
    val diagnostic = item.diagnostic
    val (label, tone) = when (diagnostic.severity) {
        Severity.ERROR -> "erro" to PillTone.Error
        Severity.WARNING -> "aviso" to PillTone.Warning
        Severity.INFO -> "info" to PillTone.Neutral
    }
    val location = listOfNotNull(item.workspacePath, diagnostic.line, diagnostic.column).joinToString(":")
    Row(
        Modifier.fillMaxWidth()
            .clickable(enabled = item.workspacePath != null && diagnostic.line != null, onClick = onClick)
            .padding(horizontal = AcademicTheme.spacing.stackMd, vertical = AcademicTheme.spacing.listRowVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
    ) {
        StatusPill(label, tone)
        Text(
            location,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = AcademicTheme.colors.textMuted,
        )
        Text(
            diagnostic.message.lineSequence().first(),
            style = MaterialTheme.typography.bodyMedium,
            color = AcademicTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
