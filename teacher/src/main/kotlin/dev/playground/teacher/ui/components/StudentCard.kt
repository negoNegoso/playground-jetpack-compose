package dev.playground.teacher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill
import dev.playground.teacher.presentation.StudentCardUiState

/** Card de um computador. Fora da rede: borda vermelha e botão para tirar da lista. */
@Composable
fun StudentCard(student: StudentCardUiState, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AcademicTheme.colors
    val border = if (student.isOnline) colors.cardBorder else MaterialTheme.colorScheme.error
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(if (student.isOnline) 1.dp else 2.dp, border),
    ) {
        Column(Modifier.padding(AcademicTheme.spacing.stackMd), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                student.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                student.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(student.statusText, student.statusTone)
                if (student.isOutdated) StatusPill("Versão antiga", PillTone.Warning)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    student.presenceText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (student.isOnline) colors.textMuted else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                if (!student.isOnline) {
                    SecondaryButton(onClick = onDismiss, size = ButtonSize.Small) {
                        Text("Dispensar", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
