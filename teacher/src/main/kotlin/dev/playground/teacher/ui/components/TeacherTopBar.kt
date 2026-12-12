package dev.playground.teacher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill
import dev.playground.designsystem.components.UpdateBadge
import dev.playground.updater.UpdateNotice

/** Cabeçalho: marca e contadores de quem está na rede. */
@Composable
fun TeacherTopBar(
    onlineCount: Int,
    offlineCount: Int,
    raisedHandsCount: Int,
    notice: String?,
    selfUpdate: UpdateNotice?,
    onInstallSelfUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = AcademicTheme.spacing
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(horizontal = spacing.stackLg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.stackMd),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(32.dp).background(AcademicTheme.colors.brand, MaterialTheme.shapes.small),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("{ }", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Text("Playground Professor", style = MaterialTheme.typography.headlineSmall, color = AcademicTheme.colors.text)
                }
                Box(Modifier.weight(1f)) {
                    notice?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.brand) }
                }
                selfUpdate?.let { UpdateBadge(it.text, it.actionLabel, onInstallSelfUpdate, details = it.details) }
                StatusPill("$onlineCount online", if (onlineCount > 0) PillTone.Success else PillTone.Neutral)
                if (raisedHandsCount > 0) {
                    StatusPill(if (raisedHandsCount == 1) "1 mão levantada" else "$raisedHandsCount mãos levantadas", PillTone.Warning)
                }
                if (offlineCount > 0) StatusPill("$offlineCount fora da rede", PillTone.Error)
            }
            HorizontalDivider(color = AcademicTheme.colors.cardBorder)
        }
    }
}
