package dev.playground.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.playground.designsystem.AcademicBreakpoints
import dev.playground.designsystem.AcademicTheme
import dev.playground.designsystem.WindowWidthClass
import dev.playground.designsystem.components.PillTone
import dev.playground.designsystem.components.StatusPill

/**
 * Rodapé: estado da compilação, o último aviso (por exemplo, cola bloqueada) e, à direita, [trailing].
 * Abaixo da janela larga (Expanded) os itens quebram linha, para a faixa da prova não ficar espremida.
 */
@Composable
fun StatusBar(
    isCompiling: Boolean,
    lastCompileMillis: Long?,
    notice: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val (text, tone) = when {
        isCompiling -> "Compilando…" to PillTone.Warning
        lastCompileMillis != null -> "Compilado em $lastCompileMillis ms" to PillTone.Success
        else -> "Pronto" to PillTone.Neutral
    }
    val barModifier = modifier.fillMaxWidth()
        .padding(start = AcademicTheme.spacing.gutter, end = AcademicTheme.spacing.gutter, bottom = AcademicTheme.spacing.listRowComfortable)
    val gap = Arrangement.spacedBy(AcademicTheme.spacing.stackMd)
    BoxWithConstraints(barModifier) {
        // Janela compacta ou média: o que não cabe desce de linha (a faixa da prova ganha a linha inteira em vez de
        // ficar espremida numa letra por linha). Janela larga: uma linha só, com [trailing] à direita.
        if (AcademicBreakpoints.widthClassOf(maxWidth) != WindowWidthClass.Expanded) {
            FlowRow(
                horizontalArrangement = gap,
                verticalArrangement = Arrangement.spacedBy(AcademicTheme.spacing.stackSm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                StatusContent(text, tone, notice)
                trailing()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                StatusContent(text, tone, notice)
                Spacer(Modifier.weight(1f))
                trailing()
            }
        }
    }
}

@Composable
private fun StatusContent(text: String, tone: PillTone, notice: String?) {
    StatusPill(text, tone)
    if (notice != null) {
        Text(notice, style = MaterialTheme.typography.labelLarge, color = AcademicTheme.colors.brand)
    }
}
