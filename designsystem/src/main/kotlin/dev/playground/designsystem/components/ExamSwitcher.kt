package dev.playground.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import dev.playground.designsystem.AcademicSizes
import dev.playground.designsystem.AcademicTheme

/**
 * Seletor das provas abertas do aluno, numa linha acima dos painéis; a [ExamBand] da prova escolhida fica no
 * rodapé (v3.0.0: várias provas ao mesmo tempo). Uma aba por
 * prova com o título e o tempo curto; a escolhida fica destacada e a faixa e o painel Prova mostram ela.
 * As abas nunca quebram linha: em janela estreita a linha rola de lado, então o seletor ocupa uma linha só.
 */
@Composable
fun ExamSwitcher(state: ExamSwitcherUiState, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = spacing.stackMd, vertical = spacing.stackSm),
        horizontalArrangement = Arrangement.spacedBy(spacing.stackSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.exams.forEach { exam -> ExamTab(exam, exam.id == state.selectedId) { onSelect(exam.id) } }
    }
}

@Composable
private fun ExamTab(exam: ExamTabUiState, isSelected: Boolean, onClick: () -> Unit) {
    val colors = AcademicTheme.colors
    val shape = MaterialTheme.shapes.extraLarge
    Row(
        Modifier
            .defaultMinSize(minHeight = AcademicSizes.examTabMinHeight)
            .background(if (isSelected) colors.brandTint else MaterialTheme.colorScheme.surface, shape)
            .border(AcademicSizes.examTabBorder, if (isSelected) colors.brand else colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
            }
            .padding(horizontal = AcademicTheme.spacing.stackMd),
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val textColor = if (isSelected) colors.brand else colors.text
        Text(exam.title, style = MaterialTheme.typography.labelLarge, color = textColor, maxLines = 1)
        Text(exam.timeText, style = MaterialTheme.typography.labelMedium, color = if (isSelected) colors.brand else colors.textMuted, maxLines = 1)
        if (exam.isNew) {
            Box(
                Modifier.size(AcademicSizes.examTabNewDot).background(colors.warning, CircleShape)
                    .semantics { contentDescription = "nova" },
            )
        }
    }
}
