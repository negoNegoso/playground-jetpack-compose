package dev.playground.teacher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.StudentCard
import dev.playground.designsystem.components.StudentCardActions
import dev.playground.designsystem.components.StudentCardUiState

/** Grade de cards, um por computador. [actionsFor] monta as ações de cada card. */
@Composable
fun StudentGrid(
    students: List<StudentCardUiState>,
    actionsFor: (StudentCardUiState) -> StudentCardActions,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    if (students.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Nenhum playground conectado ainda.",
                style = MaterialTheme.typography.bodyMedium,
                color = AcademicTheme.colors.textMuted,
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = AcademicSizes.studentCardMinWidth),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(spacing.stackMd),
        horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
        verticalArrangement = Arrangement.spacedBy(spacing.stackMd),
    ) {
        items(students, key = { it.id }) { student -> StudentCard(student, actionsFor(student)) }
    }
}
