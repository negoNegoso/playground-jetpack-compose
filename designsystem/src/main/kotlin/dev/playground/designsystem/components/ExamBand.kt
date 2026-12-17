package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass

/**
 * Faixa da prova no aluno: título, tempo, comprovante, avisos e "Entregar agora…" (que pede confirmação). Só desenha o estado.
 * A prévia "como o aluno vê" do professor usa a mesma faixa, com o tempo parado e sem o botão.
 * Em janela estreita (compacta) o botão desce para a linha de baixo, para o texto não ficar espremido.
 */
@Composable
fun ExamBand(state: ExamBandUiState, onSubmitNow: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = spacing.stackMd, vertical = spacing.stackSm)) {
        val compact = AcademicBreakpoints.widthClassOf(maxWidth) == WindowWidthClass.Compact
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
                ExamBandInfo(state)
                ExamBandAction(state, onSubmitNow)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.gutter),
            ) {
                ExamBandInfo(state, Modifier.weight(1f))
                ExamBandAction(state, onSubmitNow)
            }
        }
    }
}

@Composable
private fun ExamBandInfo(state: ExamBandUiState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(state.title, style = MaterialTheme.typography.titleSmall)
        Text(state.timeText, style = MaterialTheme.typography.bodyMedium)
        state.receiptText?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted)
        }
        state.refusal?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        state.warning?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ExamBandAction(state: ExamBandUiState, onSubmitNow: () -> Unit) {
    if (state.canSubmitNow) {
        PrimaryButton(onClick = onSubmitNow, size = ButtonSize.Small) {
            Text("Entregar agora…", style = MaterialTheme.typography.labelMedium)
        }
    }
}
