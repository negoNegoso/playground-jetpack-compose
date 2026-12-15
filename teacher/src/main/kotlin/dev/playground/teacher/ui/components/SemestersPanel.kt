package dev.playground.teacher.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.playground.classroom.teacher.Semester
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.PanelCard
import dev.playground.designsystem.components.PanelHeader
import dev.playground.designsystem.components.PrimaryButton
import dev.playground.designsystem.components.SecondaryButton

/**
 * Lista de semestres (Professor-0c-semestres no canvas). Cada linha quebra o nome e as ações
 * em janelas estreitas; as ações rolam na horizontal se não couberem. Só desenha o que recebe.
 */
@Composable
fun SemestersPanel(
    semesters: List<Semester>,
    onNew: () -> Unit,
    onRename: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    PanelCard(modifier) {
        PanelHeader(title = "Semestres", trailing = {
            PrimaryButton(onClick = onNew, size = ButtonSize.Small) { Text("Novo semestre") }
        })
        if (semesters.isEmpty()) {
            Text(
                "Nenhum semestre cadastrado ainda.",
                style = MaterialTheme.typography.bodyMedium,
                color = AcademicTheme.colors.textMuted,
                modifier = Modifier.padding(horizontal = AcademicTheme.spacing.stackMd, vertical = AcademicTheme.spacing.stackSm),
            )
            return@PanelCard
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = AcademicTheme.spacing.stackMd),
            verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.gutter),
        ) {
            semesters.forEach { semester ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm)) {
                    Text(semester.name, style = MaterialTheme.typography.bodyLarge, color = AcademicTheme.colors.text)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
                    ) {
                        SecondaryButton(onClick = { onRename(semester.id) }, size = ButtonSize.Small) { Text("Renomear") }
                        SecondaryButton(onClick = { onRemove(semester.id) }, size = ButtonSize.Small) { Text("Remover") }
                    }
                }
            }
        }
    }
}
