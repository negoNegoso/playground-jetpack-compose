package dev.playground.app.ui.components.classroom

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
import dev.playground.app.classroom.ExamBandUiState
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PrimaryButton

/** Faixa da prova no aluno: título, tempo, comprovante e "Entregar agora". Só desenha o estado. */
@Composable
fun ExamBand(state: ExamBandUiState, onSubmitNow: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Row(
        modifier.fillMaxWidth().padding(horizontal = spacing.stackMd, vertical = spacing.stackSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.title, style = MaterialTheme.typography.titleSmall)
            Text(state.timeText, style = MaterialTheme.typography.bodyMedium)
            state.receiptText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
            }
            state.refusal?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        if (state.canSubmitNow) {
            PrimaryButton(onClick = onSubmitNow, size = ButtonSize.Small) {
                Text("Entregar agora", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
