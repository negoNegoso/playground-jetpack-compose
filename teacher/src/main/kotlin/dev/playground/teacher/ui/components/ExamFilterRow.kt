package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme
import dev.playground.teacher.presentation.ExamBarUiState

/**
 * Filtro da grade por prova: "Todos os alunos" e uma escolha por prova. Quebra de linha em
 * janela estreita, para os chips nunca sair da tela.
 */
@Composable
fun ExamFilterRow(
    exams: List<ExamBarUiState>,
    selectedExamId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
    ) {
        FilterChip(
            selected = selectedExamId == null,
            onClick = { onSelect(null) },
            label = { Text("Todos os alunos") },
        )
        exams.forEach { bar ->
            FilterChip(
                selected = selectedExamId == bar.examId,
                onClick = { onSelect(bar.examId) },
                label = { Text(bar.title) },
            )
        }
    }
}
