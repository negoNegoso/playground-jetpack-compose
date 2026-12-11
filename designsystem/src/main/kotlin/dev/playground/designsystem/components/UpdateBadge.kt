package dev.playground.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.playground.designsystem.AcademicTheme

/** Aviso de versão nova: pílula com o estado e, se houver, o botão da ação. */
@Composable
fun UpdateBadge(
    text: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    details: String? = null,
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
    ) {
        StatusPill(text, PillTone.Success)
        details?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AcademicTheme.colors.textMuted) }
        if (actionLabel != null) {
            PrimaryButton(onClick = onAction, size = ButtonSize.Small) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
