package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.app.ui.components.common.PillTone
import dev.playground.app.ui.components.common.StatusPill
import dev.playground.app.ui.theme.AcademicTheme

/** Rodapé: estado da compilação e o último aviso (por exemplo, cola bloqueada). */
@Composable
fun StatusBar(isCompiling: Boolean, lastCompileMillis: Long?, notice: String?, modifier: Modifier = Modifier) {
    val (text, tone) = when {
        isCompiling -> "Compilando…" to PillTone.Warning
        lastCompileMillis != null -> "Compilado em $lastCompileMillis ms" to PillTone.Success
        else -> "Pronto" to PillTone.Neutral
    }
    Row(
        modifier.fillMaxWidth().padding(start = AcademicTheme.spacing.gutter, end = AcademicTheme.spacing.gutter, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackMd),
    ) {
        StatusPill(text, tone)
        if (notice != null) {
            Text(notice, style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.brand)
        }
    }
}
