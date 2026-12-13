package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.teacher.presentation.ExamBarUiState

/** Faixa da prova em andamento: título, tempo, entregas e as ações do professor. Só desenha o estado. */
@Composable
fun ExamBar(state: ExamBarUiState, onExtend: () -> Unit, onEnd: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Row(
        modifier.fillMaxWidth().padding(horizontal = spacing.stackMd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.title, style = MaterialTheme.typography.titleSmall)
            Text(state.timeText, style = MaterialTheme.typography.bodyMedium)
            Text(
                state.deliveriesText,
                style = MaterialTheme.typography.bodySmall,
                color = AcademicTheme.colors.textMuted,
            )
        }
        if (!state.isEnded) {
            if (state.isTimed) {
                SecondaryButton(onClick = onExtend, size = ButtonSize.Small) {
                    Text("+5 min", style = MaterialTheme.typography.labelMedium)
                }
            }
            PrimaryButton(onClick = onEnd, size = ButtonSize.Small) {
                Text("Encerrar prova", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
