package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.presentation.ProblemUiState

/** Problemas do compilador no código do aluno. */
@Composable
fun ProblemsList(problems: List<ProblemUiState>, modifier: Modifier = Modifier) {
    val colors = AcademicTheme.colors
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
        if (problems.isEmpty()) {
            Text("Nenhum problema.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        problems.forEach { problem ->
            Row(horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
                Text(
                    if (problem.isError) "●" else "▲",
                    color = if (problem.isError) MaterialTheme.colorScheme.error else colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Column {
                    problem.location?.let {
                        Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                    }
                    Text(problem.text, style = MaterialTheme.typography.bodySmall, color = colors.text)
                }
            }
        }
    }
}
