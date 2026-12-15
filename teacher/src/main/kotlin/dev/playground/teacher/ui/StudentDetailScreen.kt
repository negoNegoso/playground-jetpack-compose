package dev.playground.teacher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PanelHeader
import dev.playground.designsystem.components.PreviewThumbnail
import dev.playground.designsystem.components.SecondaryButton
import dev.playground.designsystem.components.StatusPill
import dev.playground.teacher.presentation.StudentDetailUiState
import dev.playground.teacher.ui.components.CodeViewer
import dev.playground.teacher.ui.components.ProblemsList

/** Tela de um aluno: código (só leitura) à esquerda; preview e problemas à direita. */
@Composable
fun StudentDetailScreen(state: StudentDetailUiState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Column(modifier.fillMaxSize()) {
        PanelHeader("${state.card.title} · ${state.card.subtitle}") {
            StatusPill(state.card.statusText, state.card.statusTone)
            SecondaryButton(onClick = onBack, size = ButtonSize.Small) {
                Text("Voltar", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(Modifier.weight(1f).padding(spacing.stackMd), horizontalArrangement = Arrangement.spacedBy(spacing.gutter)) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val empty = state.emptyText
                if (empty != null) {
                    Text(
                        empty,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AcademicTheme.colors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(spacing.stackLg),
                    )
                } else {
                    CodeViewer(state.files, state.activeFile, state.code, Modifier.fillMaxSize())
                }
            }
            Column(
                Modifier.width(AcademicSizes.studentDetailPanelWidth).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
            ) {
                Text("Preview", style = MaterialTheme.typography.titleSmall)
                PreviewThumbnail(state.preview, state.previewText)
                Text("Problemas (${state.problems.size})", style = MaterialTheme.typography.titleSmall)
                ProblemsList(state.problems, Modifier.weight(1f))
            }
        }
    }
}
