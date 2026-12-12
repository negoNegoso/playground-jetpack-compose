package dev.playground.app.ui.components.classroom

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
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.ButtonSize
import dev.playground.designsystem.components.SecondaryButton

/** Aviso do professor em destaque, acima do editor, até o aluno fechar. */
@Composable
fun AnnouncementBanner(text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = AcademicTheme.spacing
    Surface(
        modifier.fillMaxWidth().padding(start = spacing.gutter, end = spacing.gutter, top = spacing.gutter),
        shape = MaterialTheme.shapes.large,
        color = AcademicTheme.colors.warningContainer,
    ) {
        Row(
            Modifier.padding(spacing.stackMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Aviso do professor", style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.warning)
                Text(text, style = MaterialTheme.typography.bodyLarge, color = AcademicTheme.colors.text)
            }
            SecondaryButton(onClick = onDismiss, size = ButtonSize.Small) {
                Text("Fechar", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
